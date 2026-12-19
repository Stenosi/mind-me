//! Google sign-in and the hidden Drive folder: reading it, adding new saves, and writing changes and deletions of saves and collections. The tokens stay on this side: the page never sees them.
//!
//! Sign-in is the one Google gives to desktop apps: the system browser, an answer on 127.0.0.1 and PKCE. The lasting
//! token is kept in the Windows Credential Manager.

use base64::{engine::general_purpose::URL_SAFE_NO_PAD, Engine};
use serde_json::{json, Value};
use sha2::{Digest, Sha256};
use std::{
    io::{BufRead, BufReader, Write},
    net::TcpListener,
    time::{Duration, Instant},
};
use tauri::State;
use tokio::sync::Mutex;

const CLIENT_ID: &str = env!("MINDME_CLIENT_ID");
const CLIENT_SECRET: &str = env!("MINDME_CLIENT_SECRET");
const SCOPE: &str = "https://www.googleapis.com/auth/drive.appdata";
const AUTH: &str = "https://accounts.google.com/o/oauth2/v2/auth";
const TOKEN: &str = "https://oauth2.googleapis.com/token";
const API: &str = "https://www.googleapis.com/drive/v3";
const UPLOAD: &str = "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id";
/// How long the browser is waited for.
const SIGN_IN_WAIT: Duration = Duration::from_secs(300);
/// The largest picture that is read into the page.
const FILE_LIMIT: usize = 25 * 1024 * 1024;

#[derive(Default)]
pub struct Session {
    http: reqwest::Client,
    /// The short-lived token and when it stops being good.
    access: Mutex<Option<(String, Instant)>>,
}

fn keeper() -> Result<keyring::Entry, String> {
    keyring::Entry::new("Mind Me", "google-refresh-token").map_err(text)
}

fn text(error: impl std::fmt::Display) -> String {
    error.to_string()
}

fn random() -> Result<String, String> {
    let mut bytes = [0u8; 32];
    getrandom::fill(&mut bytes).map_err(text)?;
    Ok(URL_SAFE_NO_PAD.encode(bytes))
}

/// "setup" when this build has no Google client, otherwise whether an account is connected.
#[tauri::command]
pub fn sign_in_state() -> &'static str {
    if CLIENT_ID.is_empty() {
        "setup"
    } else if keeper().and_then(|k| k.get_password().map_err(text)).is_ok() {
        "connected"
    } else {
        "disconnected"
    }
}

/// Waits for the browser to come back and returns the code it brings. Other requests are answered and ignored.
fn wait_for_code(listener: TcpListener, state: String) -> Result<String, String> {
    listener.set_nonblocking(true).map_err(text)?;
    let until = Instant::now() + SIGN_IN_WAIT;
    loop {
        if Instant::now() > until {
            return Err("timeout".into());
        }
        let Ok((mut stream, _)) = listener.accept() else {
            std::thread::sleep(Duration::from_millis(100));
            continue;
        };
        stream.set_nonblocking(false).map_err(text)?;
        stream.set_read_timeout(Some(Duration::from_secs(5))).map_err(text)?;
        let mut line = String::new();
        if BufReader::new(&stream).read_line(&mut line).is_err() {
            continue;
        }
        let path = line.split_whitespace().nth(1).unwrap_or_default();
        let Ok(url) = url::Url::parse(&format!("http://127.0.0.1{path}")) else { continue };
        let value = |name: &str| url.query_pairs().find(|(k, _)| k == name).map(|(_, v)| v.into_owned());
        // Only the answer to this very request counts.
        if value("state").as_deref() != Some(state.as_str()) {
            let _ = stream.write_all(b"HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n");
            continue;
        }
        let code = value("code");
        let page = if code.is_some() {
            "<!doctype html><meta charset=utf-8><title>Mind Me</title><body style='font:700 20px sans-serif;text-align:center;margin-top:20vh'>Mind Me ✓"
        } else {
            "<!doctype html><meta charset=utf-8><title>Mind Me</title><body style='font:700 20px sans-serif;text-align:center;margin-top:20vh'>Mind Me ✕"
        };
        let _ = write!(
            stream,
            "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: {}\r\nConnection: close\r\n\r\n{page}",
            page.len()
        );
        return code.ok_or_else(|| value("error").unwrap_or_else(|| "refused".into()));
    }
}

async fn token_request(http: &reqwest::Client, form: &[(&str, &str)]) -> Result<Value, String> {
    let response = http.post(TOKEN).form(form).send().await.map_err(text)?;
    let status = response.status();
    let body: Value = response.json().await.map_err(text)?;
    if status.is_success() {
        Ok(body)
    } else {
        Err(body["error"].as_str().unwrap_or("sign-in failed").to_string())
    }
}

fn expiry(body: &Value) -> Instant {
    // A minute of margin, so that a token never ends in the middle of a call.
    Instant::now() + Duration::from_secs(body["expires_in"].as_u64().unwrap_or(3600).saturating_sub(60))
}

#[tauri::command]
pub async fn sign_in(session: State<'_, Session>) -> Result<(), String> {
    if CLIENT_ID.is_empty() {
        return Err("setup".into());
    }
    let listener = TcpListener::bind("127.0.0.1:0").map_err(text)?;
    let redirect = format!("http://127.0.0.1:{}", listener.local_addr().map_err(text)?.port());
    let verifier = random()?;
    let state = random()?;
    let challenge = URL_SAFE_NO_PAD.encode(Sha256::digest(verifier.as_bytes()));
    let address = url::Url::parse_with_params(
        AUTH,
        &[
            ("client_id", CLIENT_ID),
            ("redirect_uri", redirect.as_str()),
            ("response_type", "code"),
            ("scope", SCOPE),
            ("code_challenge", challenge.as_str()),
            ("code_challenge_method", "S256"),
            ("state", state.as_str()),
            ("access_type", "offline"),
            ("prompt", "consent"),
        ],
    )
    .map_err(text)?;
    open::that_detached(address.as_str()).map_err(text)?;
    let code = tauri::async_runtime::spawn_blocking(move || wait_for_code(listener, state)).await.map_err(text)??;
    let body = token_request(
        &session.http,
        &[
            ("client_id", CLIENT_ID),
            ("client_secret", CLIENT_SECRET),
            ("code", &code),
            ("code_verifier", &verifier),
            ("grant_type", "authorization_code"),
            ("redirect_uri", &redirect),
        ],
    )
    .await?;
    // The box of the Drive permission can be left unticked on Google's page.
    if !body["scope"].as_str().unwrap_or_default().split(' ').any(|s| s == SCOPE) {
        return Err("no-drive-permission".into());
    }
    let refresh = body["refresh_token"].as_str().ok_or("no lasting token")?;
    keeper()?.set_password(refresh).map_err(text)?;
    let access = body["access_token"].as_str().ok_or("no token")?.to_string();
    *session.access.lock().await = Some((access, expiry(&body)));
    Ok(())
}

/// Forgets the account on this computer. The permission is not revoked at Google: that would also sign out the phone
/// and the extension, which belong to the same Google project.
#[tauri::command]
pub async fn sign_out(app: tauri::AppHandle, session: State<'_, Session>) -> Result<(), String> {
    *session.access.lock().await = None;
    crate::files::forget(&app);
    match keeper()?.delete_credential() {
        Ok(()) | Err(keyring::Error::NoEntry) => Ok(()),
        Err(e) => Err(text(e)),
    }
}

async fn access_token(session: &Session, fresh: bool) -> Result<String, String> {
    let mut access = session.access.lock().await;
    if let Some((token, until)) = access.as_ref() {
        if !fresh && Instant::now() < *until {
            return Ok(token.clone());
        }
    }
    let refresh = keeper()?.get_password().map_err(|_| "signed-out".to_string())?;
    let body = token_request(
        &session.http,
        &[("client_id", CLIENT_ID), ("client_secret", CLIENT_SECRET), ("refresh_token", &refresh), ("grant_type", "refresh_token")],
    )
    .await
    .map_err(|e| if e == "invalid_grant" { "signed-out".to_string() } else { e })?;
    let token = body["access_token"].as_str().ok_or("no token")?.to_string();
    *access = Some((token.clone(), expiry(&body)));
    Ok(token)
}

/// One authorised call. A token refused by Drive is replaced once, then the call is repeated.
async fn call(session: &Session, request: impl Fn() -> reqwest::RequestBuilder) -> Result<reqwest::Response, String> {
    let token = access_token(session, false).await?;
    let mut response = request().bearer_auth(&token).send().await.map_err(text)?;
    if response.status() == reqwest::StatusCode::UNAUTHORIZED {
        let token = access_token(session, true).await?;
        response = request().bearer_auth(&token).send().await.map_err(text)?;
    }
    if response.status().is_success() {
        Ok(response)
    } else {
        Err(format!("Drive {}", response.status().as_u16()))
    }
}

async fn get(session: &Session, url: &str) -> Result<reqwest::Response, String> {
    call(session, || session.http.get(url)).await
}

/// Every file of the hidden folder: id, name, size and the revision written by the app that made it.
#[tauri::command]
pub async fn drive_list(session: State<'_, Session>) -> Result<Vec<Value>, String> {
    let mut files = Vec::new();
    let mut page = String::new();
    loop {
        let mut url = url::Url::parse_with_params(
            &format!("{API}/files"),
            &[("spaces", "appDataFolder"), ("pageSize", "1000"), ("fields", "nextPageToken,files(id,name,size,appProperties)")],
        )
        .map_err(text)?;
        if !page.is_empty() {
            url.query_pairs_mut().append_pair("pageToken", &page);
        }
        let body: Value = get(&session, url.as_str()).await?.json().await.map_err(text)?;
        for file in body["files"].as_array().into_iter().flatten() {
            files.push(json!({
                "id": file["id"],
                "name": file["name"],
                "size": file["size"].as_str().and_then(|s| s.parse::<u64>().ok()),
                "rev": file["appProperties"]["rev"].as_str().unwrap_or("0"),
            }));
        }
        match body["nextPageToken"].as_str() {
            Some(next) => page = next.to_string(),
            None => return Ok(files),
        }
    }
}

fn file_url(id: &str) -> Result<String, String> {
    if id.is_empty() || !id.chars().all(|c| c.is_ascii_alphanumeric() || c == '-' || c == '_') {
        return Err("bad file id".into());
    }
    Ok(format!("{API}/files/{id}?alt=media"))
}

#[tauri::command]
pub async fn drive_record(session: State<'_, Session>, id: String) -> Result<Value, String> {
    get(&session, &file_url(&id)?).await?.json().await.map_err(text)
}

/// A picture, handed to the page as base64.
#[tauri::command]
pub async fn drive_picture(session: State<'_, Session>, id: String) -> Result<String, String> {
    let bytes = get(&session, &file_url(&id)?).await?.bytes().await.map_err(text)?;
    if bytes.len() > FILE_LIMIT {
        return Err("too large".into());
    }
    Ok(base64::engine::general_purpose::STANDARD.encode(bytes))
}

/// Opens a web address in the browser. Only web addresses: what comes from the library never starts anything else.
#[tauri::command]
pub fn open_link(address: String) -> Result<(), String> {
    let url = url::Url::parse(&address).map_err(text)?;
    if url.scheme() != "http" && url.scheme() != "https" {
        return Err("not a web address".into());
    }
    open::that_detached(url.as_str()).map_err(text)
}

/// The id of the save inside `name` and `record`, if they are those of a new save and nothing else.
fn new_save_id<'a>(name: &str, record: &'a Value) -> Option<&'a str> {
    let id = record["key"].as_str()?;
    let is_id = id.len() == 36 && id.chars().all(|c| c.is_ascii_hexdigit() || c == '-');
    let fits = name == format!("i_{id}.json") && record["entity"] == "item" && record["deleted"] == false;
    (is_id && fits && record["rev"].is_u64() && record["device"].is_string()).then_some(id)
}

/// Adds a save made on this computer. It can only create: a file already there with that name is left as it is, so a
/// send that was cut off can be repeated without harm.
#[tauri::command]
pub async fn drive_create(session: State<'_, Session>, name: String, record: Value) -> Result<(), String> {
    new_save_id(&name, &record).ok_or("not a new save")?;
    let search = url::Url::parse_with_params(
        &format!("{API}/files"),
        &[("spaces", "appDataFolder"), ("q", format!("name = '{name}'").as_str()), ("fields", "files(id)")],
    )
    .map_err(text)?;
    let found: Value = get(&session, search.as_str()).await?.json().await.map_err(text)?;
    if found["files"].as_array().is_some_and(|files| !files.is_empty()) {
        return Ok(());
    }
    let about = json!({
        "name": name,
        "parents": ["appDataFolder"],
        "appProperties": { "rev": record["rev"].to_string(), "device": record["device"] },
    });
    let (kind, body) = multipart(&about, &record)?;
    call(&session, || session.http.post(UPLOAD).header("Content-Type", &kind).body(body.clone())).await?;
    Ok(())
}

fn is_uuid(id: &str) -> bool {
    id.len() == 36 && id.chars().all(|c| c.is_ascii_hexdigit() || c == '-')
}

/// Whether `record` may take the place of the file `name`: a save or a collection, changed or deleted, that is still
/// the same one.
fn is_change(name: &str, record: &Value) -> bool {
    let Some(key) = record["key"].as_str().filter(|key| is_uuid(key)) else { return false };
    let prefix = match record["entity"].as_str() {
        Some("item") => "i",
        Some("collection") => "c",
        _ => return false,
    };
    let content = match record["deleted"].as_bool() {
        Some(true) => true,
        Some(false) => record["fields"]["id"] == key,
        None => false,
    };
    content && name == format!("{prefix}_{key}.json") && record["rev"].is_u64() && record["device"].is_string() && record["fieldRevs"].is_object()
}

/// Writes a changed (or deleted) record over the file that holds it. The page reads the file just before, and changes
/// only what was changed here (see web/edit.js).
#[tauri::command]
pub async fn drive_update(session: State<'_, Session>, name: String, record: Value) -> Result<(), String> {
    if !is_change(&name, &record) {
        return Err("not a change".into());
    }
    let search = url::Url::parse_with_params(
        &format!("{API}/files"),
        &[("spaces", "appDataFolder"), ("q", format!("name = '{name}'").as_str()), ("fields", "files(id)")],
    )
    .map_err(text)?;
    let found: Value = get(&session, search.as_str()).await?.json().await.map_err(text)?;
    let id = found["files"][0]["id"].as_str().ok_or("missing")?;
    file_url(id)?;
    let address = format!("https://www.googleapis.com/upload/drive/v3/files/{id}?uploadType=multipart&fields=id");
    let about = json!({ "appProperties": { "rev": record["rev"].to_string(), "device": record["device"] } });
    let (kind, body) = multipart(&about, &record)?;
    call(&session, || session.http.patch(&address).header("Content-Type", &kind).body(body.clone())).await?;
    Ok(())
}

/// The two parts Drive wants: what the file is, and what it holds.
fn multipart(about: &Value, record: &Value) -> Result<(String, String), String> {
    let boundary = format!("mindme{}", random()?);
    let body = format!(
        "--{boundary}\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n{about}\r\n--{boundary}\r\nContent-Type: application/json\r\n\r\n{record}\r\n--{boundary}--"
    );
    Ok((format!("multipart/related; boundary={boundary}"), body))
}

/// The preview picture of a save, as the phone and the extension keep it. One already there is left as it is.
#[tauri::command]
pub async fn drive_preview(session: State<'_, Session>, id: String, data: String) -> Result<(), String> {
    let picture = base64::engine::general_purpose::STANDARD.decode(data).map_err(text)?;
    if !is_uuid(&id) || !picture.starts_with(&[0xff, 0xd8, 0xff]) || picture.len() > 5 * 1024 * 1024 {
        return Err("not a preview".into());
    }
    let name = format!("p_{id}.jpg");
    let search = url::Url::parse_with_params(
        &format!("{API}/files"),
        &[("spaces", "appDataFolder"), ("q", format!("name = '{name}'").as_str()), ("fields", "files(id)")],
    )
    .map_err(text)?;
    let found: Value = get(&session, search.as_str()).await?.json().await.map_err(text)?;
    if found["files"].as_array().is_some_and(|files| !files.is_empty()) {
        return Ok(());
    }
    let about = json!({ "name": name, "parents": ["appDataFolder"] });
    let boundary = format!("mindme{}", random()?);
    let mut body = format!("--{boundary}
Content-Type: application/json; charset=UTF-8

{about}
--{boundary}
Content-Type: image/jpeg

").into_bytes();
    body.extend_from_slice(&picture);
    body.extend_from_slice(format!("
--{boundary}--").as_bytes());
    let kind = format!("multipart/related; boundary={boundary}");
    call(&session, || session.http.post(UPLOAD).header("Content-Type", &kind).body(body.clone())).await?;
    Ok(())
}

/// The space of the whole Google account (Drive, Gmail and Photos), in bytes written as text; "limit" is missing
/// for an account without one.
#[tauri::command]
pub async fn drive_space(session: State<'_, Session>) -> Result<Value, String> {
    let answer: Value = get(&session, &format!("{API}/about?fields=storageQuota")).await?.json().await.map_err(text)?;
    Ok(answer["storageQuota"].clone())
}

/// A saved file as it arrives, to be written piece by piece: the phone can put files of any size on Drive.
pub async fn file_stream(session: &Session, id: &str) -> Result<reqwest::Response, String> {
    get(session, &file_url(id)?).await
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn only_a_save_or_a_collection_can_be_changed() {
        let id = "0f8fad5b-d9cb-469f-a165-70867728950e";
        let name = format!("i_{id}.json");
        let record = json!({ "entity": "item", "key": id, "deleted": false, "rev": 5, "device": "pc", "fieldRevs": {}, "fields": { "id": id } });
        assert!(is_change(&name, &record));
        let mut gone = record.clone();
        gone["deleted"] = json!(true);
        gone.as_object_mut().unwrap().remove("fields");
        assert!(is_change(&name, &gone));
        assert!(!is_change(&format!("c_{id}.json"), &record));
        let mut other = record.clone();
        other["fields"]["id"] = json!("1f8fad5b-d9cb-469f-a165-70867728950e");
        assert!(!is_change(&name, &other));
        let mut tag = record.clone();
        tag["entity"] = json!("tag");
        assert!(!is_change(&format!("t_{id}.json"), &tag));
    }

    #[test]
    fn only_a_new_save_can_be_sent() {
        let id = "0f8fad5b-d9cb-469f-a165-70867728950e";
        let record = json!({ "entity": "item", "key": id, "deleted": false, "rev": 5, "device": "pc" });
        assert_eq!(new_save_id(&format!("i_{id}.json"), &record), Some(id));
        assert_eq!(new_save_id(&format!("c_{id}.json"), &record), None);
        let mut gone = record.clone();
        gone["deleted"] = json!(true);
        assert_eq!(new_save_id(&format!("i_{id}.json"), &gone), None);
        let mut odd = record.clone();
        odd["key"] = json!("x' or name contains '");
        assert_eq!(new_save_id("i_x' or name contains '.json", &odd), None);
    }
}
