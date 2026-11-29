package com.saveforlater.app.data

import android.media.MediaMetadataRetriever

private val ISO = Regex("""P(?:(\d+)D)?T?(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)(?:\.\d+)?S)?""", RegexOption.IGNORE_CASE)

/** A length written like "PT1H2M3S", in milliseconds; null for anything else, and for zero. */
internal fun isoDurationMs(text: String?): Long? {
    val parts = ISO.matchEntire(text?.trim().orEmpty())?.groupValues ?: return null
    val (days, hours, minutes, seconds) = parts.drop(1).map { it.toLongOrNull() ?: 0L }
    return ((((days * 24 + hours) * 60 + minutes) * 60 + seconds) * 1000).takeIf { it > 0 }
}

/** A length written as a number of seconds, in milliseconds; null for anything else, and for zero. */
internal fun secondsDurationMs(text: String?): Long? =
    text?.trim()?.toDoubleOrNull()?.takeIf { it > 0 && it < 10 * 24 * 3600 }?.let { (it * 1000).toLong() }

/** The length of a video or sound file on this phone, read from the file itself. */
internal fun fileDurationMs(path: String): Long? = runCatching {
    val reader = MediaMetadataRetriever()
    try {
        reader.setDataSource(path)
        reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.takeIf { it > 0 }
    } finally {
        reader.release()
    }
}.getOrNull()

/** Sites whose public pages say how long their videos and songs are. */
private val SITES_WITH_DURATION = listOf("youtube.com", "youtu.be", "vimeo.com", "tiktok.com", "spotify.com")

internal fun siteTellsDuration(url: String): Boolean {
    val host = runCatching { java.net.URI(url).host }.getOrNull()?.lowercase() ?: return false
    return SITES_WITH_DURATION.any { host == it || host.endsWith(".$it") }
}
