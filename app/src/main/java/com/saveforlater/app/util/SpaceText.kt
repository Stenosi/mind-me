package com.saveforlater.app.util

import java.util.Locale

/** A size the way Google writes it (1 GB = 1024 MB), so that the free plan reads "15 GB". */
fun spaceText(bytes: Long, locale: Locale = Locale.getDefault()): String {
    val mb = bytes / (1024.0 * 1024)
    if (mb < 1024) return String.format(locale, "%.0f MB", mb)
    val gb = mb / 1024
    val (value, unit) = if (gb < 1024) gb to "GB" else gb / 1024 to "TB"
    val rounded = Math.round(value * 10) / 10.0
    return String.format(locale, if (rounded == Math.floor(rounded)) "%.0f %s" else "%.1f %s", rounded, unit)
}
