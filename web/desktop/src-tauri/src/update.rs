//! Updating the app from its releases on GitHub: the same repository as the phone's app, with tags like `windows-v0.2.3`
//! and the installer as a file of the release. The page asks for the list of releases, picks the newest one, and, when
//! the user agrees, asks here to fetch the installer. Only that repository is ever asked, and only for those two things.

use serde_json::Value;
use sha2::{Digest, Sha256};
use std::{io::Write, time::Duration};
use tauri::{AppHandle, Emitter};
use url::Url;

const RELEASES: &str = "https://api.github.com/repos/Stenosi/mind-me/releases?per_page=30";
/// Where the installer of a release lives. Nothing else is downloaded or run.
const INSTALLERS: &str = "https://github.com/Stenosi/mind-me/releases/download/windows-v";
/// The largest installer accepted (the real one is a few MB).
const LIMIT: u64 = 150 * 1024 * 1024;
const WHO: &str = "Mind-Me-Windows";

fn text(error: impl std::fmt::Display) -> String {
    error.to_string()
}

/// The list of releases of the repository, as GitHub gives it (the page picks the one that is for Windows).
#[tauri::command]
pub async fn update_releases() -> Result<Value, String> {
    let client = reqwest::Client::builder().user_agent(WHO).timeout(Duration::from_secs(15)).build().map_err(text)?;
    client
        .get(RELEASES)
        .header("Accept", "application/vnd.github+json")
        .send()
        .await
        .and_then(|response| response.error_for_status())
        .map_err(text)?
        .json::<Value>()
        .await
        .map_err(text)
}

/// Whether `address` is the installer of a Windows release of this repository.
fn is_installer(address: &str) -> bool {
    let Ok(url) = Url::parse(address) else { return false };
    address.starts_with(INSTALLERS)
        && url.scheme() == "https"
        && url.host_str() == Some("github.com")
        && url.query().is_none()
        && address.ends_with("-setup.exe")
        && !address.contains("..")
        && url.path_segments().is_some_and(|parts| parts.count() == 6)
}

/// The checksum GitHub gives a file ("sha256:…"), lower case, or None if it gave none or something else.
fn expected_hash(given: Option<&str>) -> Option<String> {
    let hex = given?.strip_prefix("sha256:")?.to_ascii_lowercase();
    (hex.len() == 64 && hex.bytes().all(|b| b.is_ascii_hexdigit())).then_some(hex)
}

/// Fetches the installer, checks it against the checksum GitHub gave for it, runs it without windows (`/S /NS`: no
/// shortcut on the desktop either) and closes the app, which the installer replaces and starts again.
#[tauri::command]
pub async fn update_install(app: AppHandle, address: String, sha256: Option<String>) -> Result<(), String> {
    if !is_installer(&address) {
        return Err("not an installer of this repository".into());
    }
    let name = address.rsplit('/').next().unwrap_or("MindMe-setup.exe").to_string();
    let folder = std::env::temp_dir().join("MindMe-update");
    let _ = std::fs::remove_dir_all(&folder);
    std::fs::create_dir_all(&folder).map_err(text)?;
    let path = folder.join(&name);
    let partial = folder.join(format!("{name}.part"));

    let client = reqwest::Client::builder().user_agent(WHO).timeout(Duration::from_secs(600)).build().map_err(text)?;
    let mut response = client.get(&address).send().await.and_then(|response| response.error_for_status()).map_err(text)?;
    let total = response.content_length().filter(|total| *total > 0);
    if total.is_some_and(|total| total > LIMIT) {
        return Err("the installer is larger than expected".into());
    }

    let mut hash = Sha256::new();
    let received = async {
        let mut file = std::fs::File::create(&partial).map_err(text)?;
        let (mut done, mut last) = (0u64, None);
        while let Some(piece) = response.chunk().await.map_err(text)? {
            done += piece.len() as u64;
            if done > LIMIT {
                return Err("the installer is larger than expected".to_string());
            }
            hash.update(&piece);
            file.write_all(&piece).map_err(text)?;
            if let Some(now) = total.map(|total| (done.saturating_mul(100) / total).min(100) as u8) {
                if last != Some(now) {
                    last = Some(now);
                    let _ = app.emit("update-progress", now);
                }
            }
        }
        Ok::<(), String>(())
    }
    .await;
    if let Err(error) = received {
        let _ = std::fs::remove_file(&partial);
        return Err(error);
    }

    // The file must be the one GitHub has: a different one is thrown away, never run.
    let got = hash.finalize().iter().map(|byte| format!("{byte:02x}")).collect::<String>();
    if let Some(wanted) = expected_hash(sha256.as_deref()) {
        if got != wanted {
            let _ = std::fs::remove_file(&partial);
            return Err("the installer does not match its checksum".into());
        }
    }
    std::fs::rename(&partial, &path).map_err(text)?;

    std::process::Command::new(&path).args(["/S", "/NS"]).spawn().map_err(text)?;
    app.exit(0);
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn only_installers_of_this_repository_are_run() {
        let ok = "https://github.com/Stenosi/mind-me/releases/download/windows-v0.2.3/MindMe-Windows-windows-v0.2.3-setup.exe";
        assert!(is_installer(ok));
        for bad in [
            "http://github.com/Stenosi/mind-me/releases/download/windows-v0.2.3/x-setup.exe",
            "https://github.com/Other/mind-me/releases/download/windows-v0.2.3/x-setup.exe",
            "https://github.com.evil.example/Stenosi/mind-me/releases/download/windows-v0.2.3/x-setup.exe",
            "https://github.com/Stenosi/mind-me/releases/download/v0.12.2/MindMe-v0.12.2.apk",
            "https://github.com/Stenosi/mind-me/releases/download/windows-v0.2.3/x.exe",
            "https://github.com/Stenosi/mind-me/releases/download/windows-v0.2.3/x-setup.exe?token=1",
            "https://github.com/Stenosi/mind-me/releases/download/windows-v0.2.3/../../x-setup.exe",
            "file:///C:/x-setup.exe",
        ] {
            assert!(!is_installer(bad), "{bad}");
        }
    }

    #[test]
    fn the_checksum_is_taken_only_in_its_known_form() {
        let hex = "a".repeat(64);
        assert_eq!(expected_hash(Some(&format!("sha256:{}", hex.to_uppercase()))), Some(hex.clone()));
        assert_eq!(expected_hash(Some(&hex)), None);
        assert_eq!(expected_hash(Some("sha256:abc")), None);
        assert_eq!(expected_hash(Some("md5:00000000000000000000000000000000")), None);
        assert_eq!(expected_hash(None), None);
    }
}
