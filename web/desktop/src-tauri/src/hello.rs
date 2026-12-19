//! Windows Hello (the PIN, fingerprint or face of this computer), asked before private collections are shown.

use windows::{
    core::{factory, HSTRING},
    Security::Credentials::UI::{UserConsentVerificationResult, UserConsentVerifier, UserConsentVerifierAvailability},
    Win32::{Foundation::HWND, System::WinRT::IUserConsentVerifierInterop},
};
use windows_future::IAsyncOperation;

/// Whether this computer has Windows Hello set up. Without it, private collections stay closed.
#[tauri::command]
pub async fn hello_ready() -> bool {
    tauri::async_runtime::spawn_blocking(|| {
        UserConsentVerifier::CheckAvailabilityAsync()
            .and_then(|operation| operation.join())
            .is_ok_and(|answer| answer == UserConsentVerifierAvailability::Available)
    })
    .await
    .unwrap_or(false)
}

/// Shows Windows' own prompt over the app's window. The PIN never passes through the app: only yes or no comes back.
#[tauri::command]
pub async fn hello_unlock(window: tauri::WebviewWindow, message: String) -> bool {
    let Ok(handle) = window.hwnd() else { return false };
    let handle = handle.0 as isize;
    tauri::async_runtime::spawn_blocking(move || -> windows::core::Result<bool> {
        let interop = factory::<UserConsentVerifier, IUserConsentVerifierInterop>()?;
        let operation: IAsyncOperation<UserConsentVerificationResult> =
            unsafe { interop.RequestVerificationForWindowAsync(HWND(handle as *mut _), &HSTRING::from(message))? };
        Ok(operation.join()? == UserConsentVerificationResult::Verified)
    })
    .await
    .is_ok_and(|answer| answer.unwrap_or(false))
}
