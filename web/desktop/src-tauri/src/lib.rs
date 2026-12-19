//! The Windows side of Mind Me: the window, a small search window called by a shortcut, and an icon near the clock
//! that stays when the windows are closed.

mod files;
mod google;
mod hello;
mod update;
mod web;
mod windows;

use std::sync::Mutex;
use tauri::{
    menu::{Menu, MenuItem},
    tray::{MouseButton, MouseButtonState, TrayIconBuilder, TrayIconEvent},
    AppHandle, Emitter, Manager, RunEvent, State, WindowEvent,
};
use tauri_plugin_global_shortcut::{GlobalShortcutExt, Shortcut, ShortcutState};

/// The entries of the icon's menu, kept to give them their words in the chosen language.
struct TrayTexts {
    open: MenuItem<tauri::Wry>,
    search: MenuItem<tauri::Wry>,
    quit: MenuItem<tauri::Wry>,
}

fn word_tray(texts: &TrayTexts, [open, search, quit]: &[String; 3]) -> Result<(), String> {
    texts.open.set_text(open).map_err(|e| e.to_string())?;
    texts.search.set_text(search).map_err(|e| e.to_string())?;
    texts.quit.set_text(quit).map_err(|e| e.to_string())
}

#[tauri::command]
fn set_tray_texts(app: AppHandle, texts: State<TrayTexts>, open: String, search: String, quit: String) -> Result<(), String> {
    let words = [open, search, quit];
    word_tray(&texts, &words)?;
    windows::remember(&app, |kept| kept.tray = Some(words));
    Ok(())
}

/// The argument Windows is asked to start the app with.
const HIDDEN: &str = "--hidden";

/// The keys that open the search from any program, chosen in the settings of the page.
#[derive(Default)]
struct SearchShortcut(Mutex<Option<Shortcut>>);

/// Registers `keys` in place of the previous ones (none: only removes them). False if Windows refuses them.
fn register(app: &AppHandle, keys: Option<&str>, label: Option<&str>) -> bool {
    let current = app.state::<SearchShortcut>();
    let texts = app.state::<TrayTexts>();
    let Ok(mut current) = current.0.lock() else { return false };
    if let Some(old) = current.take() {
        let _ = app.global_shortcut().unregister(old);
    }
    let _ = texts.search.set_accelerator(None::<&str>);
    let Some(keys) = keys else { return true };
    let Ok(shortcut) = keys.parse::<Shortcut>() else { return false };
    if app.global_shortcut().register(shortcut).is_err() {
        return false;
    }
    *current = Some(shortcut);
    let _ = texts.search.set_accelerator(label);
    true
}

#[tauri::command]
fn set_search_shortcut(app: AppHandle, keys: Option<String>, label: Option<String>) -> bool {
    let done = register(&app, keys.as_deref(), label.as_deref());
    if done {
        windows::remember(&app, |kept| (kept.keys, kept.label) = (keys, label));
    }
    done
}

pub fn run() {
    tauri::Builder::default()
        // First of all: opening the app again only brings back the window of the one already running.
        .plugin(tauri_plugin_single_instance::init(|app, _args, _folder| windows::show_main(app)))
        .plugin(
            tauri_plugin_global_shortcut::Builder::new()
                .with_handler(|app, _shortcut, event| {
                    if event.state() == ShortcutState::Pressed {
                        windows::toggle_quick(app);
                    }
                })
                .build(),
        )
        // Started together with the PC, the app stays near the clock without opening its window.
        .plugin(tauri_plugin_autostart::init(tauri_plugin_autostart::MacosLauncher::LaunchAgent, Some(vec![HIDDEN])))
        .setup(|app| {
            if cfg!(debug_assertions) {
                app.handle().plugin(tauri_plugin_log::Builder::default().level(log::LevelFilter::Info).build())?;
            }
            let open = MenuItem::with_id(app, "open", "Open Mind Me", true, None::<&str>)?;
            let search = MenuItem::with_id(app, "search", "Quick search", true, None::<&str>)?;
            let quit = MenuItem::with_id(app, "quit", "Quit", true, None::<&str>)?;
            let menu = Menu::with_items(app, &[&open, &search, &quit])?;
            app.manage(TrayTexts { open, search, quit });
            TrayIconBuilder::new()
                .icon(app.default_window_icon().cloned().expect("the app has an icon"))
                .tooltip("Mind Me")
                .menu(&menu)
                .show_menu_on_left_click(false)
                .on_menu_event(|app, event| match event.id.as_ref() {
                    "open" => windows::show_main(app),
                    "search" => windows::show_quick(app.clone()),
                    "quit" => app.exit(0),
                    _ => {}
                })
                .on_tray_icon_event(|tray, event| {
                    if let TrayIconEvent::Click { button: MouseButton::Left, button_state: MouseButtonState::Up, .. } = event {
                        windows::show_main(tray.app_handle());
                    }
                })
                .build(app)?;
            // What the page told the last time, since there may be no page for a while.
            let kept = windows::recall(app.handle());
            if let Some(kept) = &kept {
                if let Some(words) = &kept.tray {
                    let _ = word_tray(&app.state::<TrayTexts>(), words);
                }
                register(app.handle(), kept.keys.as_deref(), kept.label.as_deref());
            }
            if !std::env::args().any(|arg| arg == HIDDEN) {
                windows::show_main(app.handle());
            } else if kept.is_none() {
                // Never told yet: a window nobody sees sets things up and closes itself.
                windows::build(app.handle(), "main");
                windows::close_later(app.handle());
            }
            Ok(())
        })
        // The X hides the window; the app is closed from the menu of its icon. The small search window also goes away
        // as soon as something else is clicked.
        .on_window_event(|window, event| match event {
            WindowEvent::CloseRequested { api, .. } => {
                api.prevent_close();
                match window.label() {
                    "main" => windows::put_away(window.app_handle()),
                    _ => windows::hide_quick(window.app_handle().clone()),
                }
            }
            WindowEvent::Resized(_) if window.label() == "main" && window.is_minimized().unwrap_or(false) => {
                // Private collections close when the window is put away, as when leaving the app on the phone.
                let _ = window.emit("lock", ());
            }
            WindowEvent::Focused(false) if window.label() == "quick" => {
                // The page fades the panel away and then hides the window.
                let _ = window.emit("dismiss", ());
            }
            _ => {}
        })
        .manage(google::Session::default())
        .manage(SearchShortcut::default())
        .manage(windows::Windows::default())
        .invoke_handler(tauri::generate_handler![
            set_tray_texts,
            set_search_shortcut,
            windows::main_ready,
            windows::main_open,
            windows::rest,
            windows::show_quick,
            windows::quick_ready,
            windows::hide_quick,
            google::sign_in_state,
            google::sign_in,
            google::sign_out,
            google::drive_list,
            google::drive_record,
            google::drive_picture,
            google::open_link,
            google::drive_create,
            google::drive_update,
            google::drive_preview,
            google::drive_space,
            web::page_read,
            web::page_picture,
            update::update_releases,
            update::update_install,
            files::file_download,
            files::file_open,
            hello::hello_ready,
            hello::hello_unlock,
        ])
        .build(tauri::generate_context!())
        .expect("error while running Mind Me")
        // With every window closed the app goes on, near the clock; only its menu ends it.
        .run(|_app, event| {
            if let RunEvent::ExitRequested { code: None, api, .. } = event {
                api.prevent_exit();
            }
        });
}
