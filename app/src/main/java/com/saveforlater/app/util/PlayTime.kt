package com.saveforlater.app.util

/** A length of sound or video as "0:07", "12:34" or "1:02:03". */
fun formatPlayTime(millis: Long): String {
    val total = (millis.coerceAtLeast(0) + 500) / 1000
    val hours = total / 3600
    val minutes = total % 3600 / 60
    val seconds = (total % 60).toString().padStart(2, '0')
    return if (hours > 0) "$hours:${minutes.toString().padStart(2, '0')}:$seconds" else "$minutes:$seconds"
}
