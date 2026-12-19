//! Reading public pages, to give a saved link its title, picture and length.
//!
//! It always says who it is, sends no cookies and never tries to get past a sign-in: a site that does not want to
//! answer is left alone. Only addresses of the public web are asked, also after a redirect.

use base64::Engine;
use serde_json::{json, Value};
use std::{net::IpAddr, time::Duration};
use url::{Host, Url};

/// The same name the phone's reader gives, in the form programs that are not browsers use.
const WHO: &str = "Mozilla/5.0 (compatible; SaveForLaterPreview/0.1; MindMe-Windows)";
const PAGE_LIMIT: usize = 4 * 1024 * 1024;
const PICTURE_LIMIT: usize = 12 * 1024 * 1024;

fn text(error: impl std::fmt::Display) -> String {
    error.to_string()
}

/// False for this computer, the home network and anything that is not a web address.
fn public(url: &Url) -> bool {
    let outside = |ip: IpAddr| match ip {
        IpAddr::V4(a) => !(a.is_loopback() || a.is_private() || a.is_link_local() || a.is_unspecified() || a.is_broadcast()),
        IpAddr::V6(a) => !(a.is_loopback() || a.is_unspecified() || a.to_ipv4_mapped().is_some() || a.segments()[0] & 0xfe00 == 0xfc00 || a.segments()[0] & 0xffc0 == 0xfe80),
    };
    matches!(url.scheme(), "http" | "https")
        && match url.host() {
            Some(Host::Domain(name)) => {
                let name = name.trim_end_matches('.');
                name.contains('.') && !name.ends_with(".localhost") && !name.ends_with(".local")
            }
            Some(Host::Ipv4(a)) => outside(a.into()),
            Some(Host::Ipv6(a)) => outside(a.into()),
            None => false,
        }
}

async fn ask(address: &str) -> Result<reqwest::Response, String> {
    let url = Url::parse(address).map_err(text)?;
    if !public(&url) {
        return Err("not a public address".into());
    }
    let redirects = reqwest::redirect::Policy::custom(|attempt| {
        if attempt.previous().len() < 10 && public(attempt.url()) {
            attempt.follow()
        } else {
            attempt.stop()
        }
    });
    let client = reqwest::Client::builder().user_agent(WHO).redirect(redirects).timeout(Duration::from_secs(15)).build().map_err(text)?;
    client.get(url).send().await.map_err(text)
}

/// The first `limit` bytes of the answer; `whole` refuses a longer one instead of cutting it.
async fn body(mut response: reqwest::Response, limit: usize, whole: bool) -> Result<Vec<u8>, String> {
    let mut bytes = Vec::new();
    while let Some(chunk) = response.chunk().await.map_err(text)? {
        bytes.extend_from_slice(&chunk);
        if bytes.len() > limit {
            if whole {
                return Err("too large".into());
            }
            bytes.truncate(limit);
            break;
        }
    }
    Ok(bytes)
}

/// `{ status: "ok", text, url }`, or "blocked" when the site refuses, or "error".
#[tauri::command]
pub async fn page_read(address: String) -> Value {
    let Ok(response) = ask(&address).await else { return json!({ "status": "error" }) };
    let status = response.status().as_u16();
    if matches!(status, 401 | 403 | 429) {
        return json!({ "status": "blocked" });
    }
    let kind = response.headers().get("content-type").and_then(|v| v.to_str().ok()).unwrap_or_default().to_ascii_lowercase();
    if !response.status().is_success() || !(kind.is_empty() || kind.contains("html") || kind.contains("json")) {
        return json!({ "status": "error" });
    }
    let url = response.url().to_string();
    let Ok(bytes) = body(response, PAGE_LIMIT, false).await else { return json!({ "status": "error" }) };
    let page = if kind.contains("8859-1") || kind.contains("1252") {
        bytes.iter().map(|&b| b as char).collect()
    } else {
        String::from_utf8_lossy(&bytes).into_owned()
    };
    json!({ "status": "ok", "text": page, "url": url })
}

/// A page's picture, handed to the page as base64.
#[tauri::command]
pub async fn page_picture(address: String) -> Result<String, String> {
    let response = ask(&address).await?;
    if !response.status().is_success() {
        return Err("no picture".into());
    }
    Ok(base64::engine::general_purpose::STANDARD.encode(body(response, PICTURE_LIMIT, true).await?))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn only_the_public_web_is_read() {
        let ok = |a: &str| public(&Url::parse(a).unwrap());
        assert!(ok("https://example.com/a") && ok("http://93.184.216.34/"));
        for no in [
            "file:///c:/x", "http://localhost:3000", "http://127.0.0.1/", "http://192.168.1.1/", "http://10.0.0.5/",
            "http://169.254.1.1/", "http://[::1]/", "http://[fd00::1]/", "http://nas.local/", "http://router/",
        ] {
            assert!(!ok(no), "{no}");
        }
    }
}
