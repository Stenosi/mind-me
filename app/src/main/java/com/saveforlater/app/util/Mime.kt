package com.saveforlater.app.util

import android.webkit.MimeTypeMap
import com.saveforlater.app.data.ItemKind

private val DOCUMENT_MIMES = setOf(
    "application/msword",
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    "application/vnd.ms-excel",
    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    "application/vnd.ms-powerpoint",
    "application/vnd.openxmlformats-officedocument.presentationml.presentation",
    "application/vnd.oasis.opendocument.text",
    "application/vnd.oasis.opendocument.spreadsheet",
    "application/vnd.oasis.opendocument.presentation",
    "application/rtf",
    "application/epub+zip",
    "application/json",
    "application/xml",
)

/** Called images by their type, but Android cannot draw them: they are kept as plain files. */
private val UNDRAWABLE_IMAGES = setOf("image/svg+xml", "image/vnd.adobe.photoshop", "image/x-photoshop")

/** Maps a MIME type (or, failing that, the file extension) to the kind of item it becomes. */
fun kindFor(mime: String?, fileName: String?): ItemKind {
    val type = (mime?.takeIf { it.isNotBlank() && it != "application/octet-stream" && it != "*/*" }
        ?: mimeFromName(fileName)
        ?: mime.orEmpty()).lowercase()
    return when {
        type in UNDRAWABLE_IMAGES -> ItemKind.FILE
        type.startsWith("image/") -> ItemKind.IMAGE
        type.startsWith("video/") -> ItemKind.VIDEO
        type.startsWith("audio/") -> ItemKind.AUDIO
        type == "application/pdf" -> ItemKind.PDF
        type.startsWith("text/") || type in DOCUMENT_MIMES -> ItemKind.DOCUMENT
        else -> ItemKind.FILE
    }
}

fun mimeFromName(name: String?): String? {
    val ext = name?.substringAfterLast('.', "")?.lowercase().orEmpty()
    if (ext.isEmpty()) return null
    return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
}

/** Human-readable size such as "1.4 MB". */
fun formatSize(bytes: Long?): String? {
    if (bytes == null || bytes < 0) return null
    val units = listOf("B", "KB", "MB", "GB")
    var value = bytes.toDouble()
    var unit = 0
    while (value >= 1024 && unit < units.lastIndex) {
        value /= 1024
        unit++
    }
    return if (unit == 0) "$bytes B" else String.format(java.util.Locale.getDefault(), "%.1f %s", value, units[unit])
}
