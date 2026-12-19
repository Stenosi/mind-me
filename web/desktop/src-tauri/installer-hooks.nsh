; The desktop shortcut is not wanted: the last page of the installer offers it unticked. Updates made without
; the pages are run with /S /NS, which creates no shortcut at all.
!macro NSIS_HOOK_PREFINISHPAGE
  !define MUI_FINISHPAGE_SHOWREADME_NOTCHECKED
!macroend
