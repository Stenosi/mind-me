//! The Google client of the desktop app is read from `desktop/google-client.json` (never published) and built into
//! the program. Without the file the app builds all the same, and says that sign-in is not set up.

fn main() {
    let path = "../google-client.json";
    println!("cargo:rerun-if-changed={path}");
    let client = std::fs::read_to_string(path)
        .ok()
        .and_then(|text| serde_json::from_str::<serde_json::Value>(&text).ok());
    let field = |name: &str| {
        client
            .as_ref()
            .and_then(|c| c["installed"][name].as_str())
            .unwrap_or_default()
            .to_string()
    };
    println!("cargo:rustc-env=MINDME_CLIENT_ID={}", field("client_id"));
    println!("cargo:rustc-env=MINDME_CLIENT_SECRET={}", field("client_secret"));
    tauri_build::build()
}
