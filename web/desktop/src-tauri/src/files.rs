//! The files saved in the library: copied to the Downloads folder, or opened with the PC's own program.
//!
//! A saved file can be anything that was shared to the phone, so only kinds that are looked at or played are ever
//! opened (never programs or scripts), and every file written carries the mark Windows gives to downloads.

use crate::google::{file_stream, Session};
use std::io::Write;
use std::path::{Path, PathBuf};
use tauri::{AppHandle, Emitter, Manager, State};

/// The same list as OPENABLE in web/library.js, which only decides whether to offer the entry.
const OPENABLE: &[&str] = &[
    "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "avif", "tif", "tiff", "pdf", "txt", "md", "csv", "rtf",
    "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp", "epub", "mp4", "m4v", "mov", "mkv", "webm", "avi",
    "3gp", "mp3", "m4a", "aac", "wav", "ogg", "opus", "flac", "amr", "zip", "stl", "obj", "glb", "gltf", "3mf",
];

fn text(error: impl std::fmt::Display) -> String {
    error.to_string()
}

/// A name Windows accepts and that cannot leave the folder it is written in.
fn safe_name(name: &str) -> String {
    let cleaned: String = name.chars().map(|c| if c.is_control() || "<>:\"/\\|?*".contains(c) { '_' } else { c }).collect();
    let cleaned = cleaned.trim_matches([' ', '.']);
    if cleaned.is_empty() {
        return "file".into();
    }
    let (stem, extension) = split(cleaned);
    let stem: String = stem.chars().take(120).collect();
    let first = stem.split('.').next().unwrap_or_default().to_ascii_uppercase();
    let reserved = matches!(first.as_str(), "CON" | "PRN" | "AUX" | "NUL")
        || (first.len() == 4 && (first.starts_with("COM") || first.starts_with("LPT")) && first.ends_with(|c: char| c.is_ascii_digit()));
    format!("{}{stem}{extension}", if reserved { "_" } else { "" })
}

/// "photo.jpg" -> ("photo", ".jpg").
fn split(name: &str) -> (&str, &str) {
    match name.rfind('.') {
        Some(at) if at > 0 && name.len() - at <= 12 => name.split_at(at),
        _ => (name, ""),
    }
}

fn openable(name: &str) -> bool {
    let extension = split(name).1.trim_start_matches('.').to_ascii_lowercase();
    OPENABLE.contains(&extension.as_str())
}

/// The first of "name", "name (2)", "name (3)"... that is not taken in `folder`.
fn free_path(folder: &Path, name: &str) -> PathBuf {
    let (stem, extension) = split(name);
    let mut path = folder.join(name);
    let mut number = 2;
    while path.exists() {
        path = folder.join(format!("{stem} ({number}){extension}"));
        number += 1;
    }
    path
}

/// Writes what arrives beside `path`, and gives it that name only once all of it is there.
async fn save(mut response: reqwest::Response, path: &Path, mut told: impl FnMut(u8)) -> Result<(), String> {
    let total = response.content_length().filter(|total| *total > 0);
    let (mut done, mut last) = (0u64, None);
    let now = std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH).map_err(text)?;
    let partial = path.with_file_name(format!("mindme-{}.part", now.as_nanos()));
    let received = async {
        let mut file = std::fs::File::create(&partial).map_err(text)?;
        while let Some(piece) = response.chunk().await.map_err(text)? {
            file.write_all(&piece).map_err(text)?;
            done += piece.len() as u64;
            // Told only when the whole percentage changes.
            if let Some(now) = total.map(|total| percent(done, total)) {
                if last != Some(now) {
                    last = Some(now);
                    told(now);
                }
            }
        }
        Ok::<(), String>(())
    }
    .await
    .and_then(|()| std::fs::rename(&partial, path).map_err(text));
    if received.is_err() {
        let _ = std::fs::remove_file(&partial);
    }
    received?;
    mark_downloaded(path);
    Ok(())
}

fn percent(done: u64, total: u64) -> u8 {
    (done.saturating_mul(100) / total.max(1)).min(100) as u8
}

fn mark_downloaded(path: &Path) {
    let mut mark = path.as_os_str().to_owned();
    mark.push(":Zone.Identifier");
    // Not every disk keeps the mark: the file is there all the same.
    let _ = std::fs::write(mark, "[ZoneTransfer]\r\nZoneId=3\r\n");
}

fn opened_folder(app: &AppHandle) -> Result<PathBuf, String> {
    Ok(app.path().app_cache_dir().map_err(text)?.join("files"))
}

/// Removes the copies made to open files (on disconnecting).
pub fn forget(app: &AppHandle) {
    if let Ok(folder) = opened_folder(app) {
        let _ = std::fs::remove_dir_all(folder);
    }
}

/// Writes the file in Downloads, never over another one, and says the name it was given.
#[tauri::command]
pub async fn file_download(app: AppHandle, session: State<'_, Session>, id: String, name: String) -> Result<String, String> {
    let response = file_stream(&session, &id).await?;
    let folder = app.path().download_dir().map_err(text)?;
    let path = free_path(&folder, &safe_name(&name));
    save(response, &path, |now| {
        let _ = app.emit("download", (&id, now));
    })
    .await?;
    Ok(path.file_name().map(|name| name.to_string_lossy().into_owned()).unwrap_or_default())
}

#[tauri::command]
pub async fn file_open(app: AppHandle, session: State<'_, Session>, id: String, name: String) -> Result<(), String> {
    let name = safe_name(&name);
    if !openable(&name) {
        return Err("not opened".into());
    }
    let response = file_stream(&session, &id).await?; // also checks the id, used below as a folder name
    let folder = opened_folder(&app)?.join(&id);
    std::fs::create_dir_all(&folder).map_err(text)?;
    let path = folder.join(&name);
    // The copy of an earlier time may still be open in its program: then it is that one that is shown.
    if !std::fs::metadata(&path).is_ok_and(|there| Some(there.len()) == response.content_length()) {
        save(response, &path, |_| {}).await?;
    }
    open::that_detached(&path).map_err(text)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn names_stay_in_their_folder() {
        assert_eq!(safe_name("..\\..\\evil.exe"), "_.._evil.exe");
        assert_eq!(safe_name("a:b?.jpg"), "a_b_.jpg");
        assert_eq!(safe_name("..."), "file");
        assert_eq!(safe_name("CON.txt"), "_CON.txt");
        assert_eq!(safe_name("photo.jpg. "), "photo.jpg");
    }

    #[test]
    fn the_percentage_stays_within_bounds() {
        assert_eq!(percent(0, 200), 0);
        assert_eq!(percent(50, 200), 25);
        assert_eq!(percent(300, 200), 100);
    }

    #[test]
    fn programs_are_never_opened() {
        assert!(openable("a.PDF") && openable("b.jpg"));
        for name in ["a.exe", "a.bat", "a.js", "a.lnk", "a.msi", "a.ps1", "a.html", "a.svg", "a.docm", "a", "a.pdf.exe"] {
            assert!(!openable(name), "{name}");
        }
    }
}
