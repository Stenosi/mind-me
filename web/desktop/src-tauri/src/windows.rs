//! The two windows (the main one and the small search) are built when they are needed and closed when they are put
//! away. A window kept hidden costs about 100 MB; with none, only the icon near the clock is left.
//!
//! What is needed while no page is running (the shortcut, the words of the icon's menu, where the window was) is
//! kept in a small file.

use serde::{Deserialize, Serialize};
use std::{
    sync::{
        atomic::{AtomicBool, AtomicU32, Ordering},
        Mutex,
    },
    thread,
    time::Duration,
};
use tauri::{AppHandle, Emitter, Manager, PhysicalPosition, PhysicalSize, WebviewWindow, WebviewWindowBuilder};

/// A page that does not say it is ready is shown anyway, so the window never goes missing.
const SHOWN_ANYWAY: Duration = Duration::from_secs(5);
/// A main window put away is closed after this long even if its page never says it is done.
const MAIN_KEPT: Duration = Duration::from_secs(60);
/// The small search stays ready for a while, so that one search after another is immediate.
const QUICK_KEPT: Duration = Duration::from_secs(180);

#[derive(Default, Serialize, Deserialize, Clone)]
pub struct Remembered {
    pub keys: Option<String>,
    pub label: Option<String>,
    pub tray: Option<[String; 3]>,
    /// Left, top, width, height, and whether it filled the screen.
    pub place: Option<(i32, i32, u32, u32, bool)>,
}

#[derive(Default)]
pub struct Windows {
    remembered: Mutex<Remembered>,
    /// Whether each window is meant to be on screen.
    main_wanted: AtomicBool,
    quick_wanted: AtomicBool,
    /// Counted at every showing and hiding: a closing planned before the last one is given up.
    main_turn: AtomicU32,
    quick_turn: AtomicU32,
}

fn file(app: &AppHandle) -> Option<std::path::PathBuf> {
    Some(app.path().app_config_dir().ok()?.join("windows.json"))
}

/// Reads what was kept. None the first time, when the page has not yet told anything.
pub fn recall(app: &AppHandle) -> Option<Remembered> {
    let kept: Remembered = serde_json::from_slice(&std::fs::read(file(app)?).ok()?).ok()?;
    if let Ok(mut remembered) = app.state::<Windows>().remembered.lock() {
        *remembered = kept.clone();
    }
    Some(kept)
}

pub fn remember(app: &AppHandle, change: impl FnOnce(&mut Remembered)) {
    let state = app.state::<Windows>();
    let Ok(mut remembered) = state.remembered.lock() else { return };
    change(&mut remembered);
    let Some(file) = file(app) else { return };
    let _ = file.parent().map(std::fs::create_dir_all);
    if let Ok(text) = serde_json::to_vec(&*remembered) {
        let _ = std::fs::write(file, text);
    }
}

/// On its own thread: building a window from an event of another one would block Windows.
pub fn build(app: &AppHandle, label: &'static str) {
    let app = app.clone();
    thread::spawn(move || {
        if app.get_webview_window(label).is_some() {
            return;
        }
        let Some(config) = app.config().app.windows.iter().find(|w| w.label == label).cloned() else { return };
        match WebviewWindowBuilder::from_config(&app, &config).and_then(|builder| builder.build()) {
            Ok(window) if label == "main" => put_back(&app, &window),
            Ok(_) => {}
            Err(error) => log::error!("window {label}: {error}"),
        }
    });
}

/// Where the main window was the last time, if that is still on a screen.
fn put_back(app: &AppHandle, window: &WebviewWindow) {
    let place = app.state::<Windows>().remembered.lock().ok().and_then(|r| r.place);
    let Some((x, y, width, height, _)) = place else { return };
    let seen = window.available_monitors().unwrap_or_default().iter().any(|screen| {
        let (at, size) = (screen.position(), screen.size());
        x + width as i32 / 2 >= at.x && x + (width as i32 / 2) < at.x + size.width as i32 && y >= at.y - 20 && y < at.y + size.height as i32
    });
    if seen {
        let _ = window.set_size(PhysicalSize::new(width, height));
        let _ = window.set_position(PhysicalPosition::new(x, y));
    }
}

fn keep_place(app: &AppHandle, window: &WebviewWindow) {
    if window.is_minimized().unwrap_or(true) {
        return;
    }
    let full = window.is_maximized().unwrap_or(false);
    let now = window.outer_position().ok().zip(window.inner_size().ok());
    remember(app, |kept| match (full, kept.place, now) {
        // Filling the screen: the size to go back to is the one from before.
        (true, Some((x, y, width, height, _)), _) => kept.place = Some((x, y, width, height, true)),
        (_, _, Some((at, size))) => kept.place = Some((at.x, at.y, size.width, size.height, full)),
        _ => {}
    });
}

fn bring_up(app: &AppHandle, window: &WebviewWindow) {
    if !window.is_visible().unwrap_or(false) && app.state::<Windows>().remembered.lock().is_ok_and(|r| r.place.is_some_and(|p| p.4)) {
        let _ = window.maximize();
    }
    let _ = window.show();
    let _ = window.unminimize();
    let _ = window.set_focus();
}

pub fn show_main(app: &AppHandle) {
    let state = app.state::<Windows>();
    state.main_wanted.store(true, Ordering::SeqCst);
    state.main_turn.fetch_add(1, Ordering::SeqCst);
    if let Some(window) = app.get_webview_window("main") {
        bring_up(app, &window);
        return;
    }
    build(app, "main");
    let app = app.clone();
    thread::spawn(move || {
        thread::sleep(SHOWN_ANYWAY);
        if let Some(window) = app.get_webview_window("main") {
            if app.state::<Windows>().main_wanted.load(Ordering::SeqCst) && !window.is_visible().unwrap_or(true) {
                bring_up(&app, &window);
            }
        }
    });
}

/// The page is drawn and can be seen. False when it was built only to set things up, with no window to show.
#[tauri::command]
pub fn main_ready(app: AppHandle) -> bool {
    let wanted = app.state::<Windows>().main_wanted.load(Ordering::SeqCst);
    if wanted {
        if let Some(window) = app.get_webview_window("main") {
            bring_up(&app, &window);
        }
    }
    wanted
}

#[tauri::command]
pub fn main_open(app: AppHandle) -> bool {
    app.get_webview_window("main").is_some()
}

/// The X: the window goes at once, the page sends what is waiting and then asks to be closed.
pub fn put_away(app: &AppHandle) {
    let state = app.state::<Windows>();
    state.main_wanted.store(false, Ordering::SeqCst);
    if let Some(window) = app.get_webview_window("main") {
        keep_place(app, &window);
        let _ = window.hide();
        let _ = window.emit("put-away", ());
    }
    close_later(app);
}

pub fn close_later(app: &AppHandle) {
    let turn = app.state::<Windows>().main_turn.fetch_add(1, Ordering::SeqCst) + 1;
    let app = app.clone();
    thread::spawn(move || {
        thread::sleep(MAIN_KEPT);
        let state = app.state::<Windows>();
        if state.main_turn.load(Ordering::SeqCst) == turn && !state.main_wanted.load(Ordering::SeqCst) {
            if let Some(window) = app.get_webview_window("main") {
                let _ = window.destroy();
            }
        }
    });
}

/// The page is done: nothing is left to send.
#[tauri::command]
pub fn rest(app: AppHandle) {
    if !app.state::<Windows>().main_wanted.load(Ordering::SeqCst) {
        if let Some(window) = app.get_webview_window("main") {
            let _ = window.destroy();
        }
    }
}

fn bring_up_quick(window: &WebviewWindow) {
    let _ = window.center();
    let _ = window.show();
    let _ = window.set_focus();
    let _ = window.emit("shown", ());
}

#[tauri::command]
pub fn show_quick(app: AppHandle) {
    let state = app.state::<Windows>();
    state.quick_wanted.store(true, Ordering::SeqCst);
    state.quick_turn.fetch_add(1, Ordering::SeqCst);
    match app.get_webview_window("quick") {
        Some(window) => bring_up_quick(&window),
        None => build(&app, "quick"),
    }
}

/// The small search is built and listening: only now it can come in with its movement.
#[tauri::command]
pub fn quick_ready(app: AppHandle) {
    if app.state::<Windows>().quick_wanted.load(Ordering::SeqCst) {
        if let Some(window) = app.get_webview_window("quick") {
            bring_up_quick(&window);
        }
    }
}

#[tauri::command]
pub fn hide_quick(app: AppHandle) {
    let state = app.state::<Windows>();
    state.quick_wanted.store(false, Ordering::SeqCst);
    let turn = state.quick_turn.fetch_add(1, Ordering::SeqCst) + 1;
    let Some(window) = app.get_webview_window("quick") else { return };
    let _ = window.hide();
    let app = app.clone();
    thread::spawn(move || {
        thread::sleep(QUICK_KEPT);
        if app.state::<Windows>().quick_turn.load(Ordering::SeqCst) == turn {
            let _ = window.destroy();
        }
    });
}

/// The shortcut opens the search and, pressed again, closes it.
pub fn toggle_quick(app: &AppHandle) {
    let open = app.get_webview_window("quick").is_some_and(|window| window.is_visible().unwrap_or(false));
    if open {
        let _ = app.emit_to("quick", "dismiss", ());
    } else {
        show_quick(app.clone());
    }
}
