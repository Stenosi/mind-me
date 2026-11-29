package com.saveforlater.app.util

/**
 * The point of view a 3D model's preview was taken from is written inside the picture itself, as a JPEG comment: it then
 * follows the picture into backups and to other devices. The text is the viewer's own (see assets/viewer/viewer.js).
 */
private const val PREFIX = "mindme-view:"
private const val COMMENT = 0xFE
private const val START_OF_SCAN = 0xDA

private class Segment(val marker: Int, val start: Int, val end: Int)

/** The header segments of a JPEG, up to the picture data. Empty when [jpeg] is not one. */
private fun segments(jpeg: ByteArray): List<Segment> {
    fun at(i: Int) = jpeg[i].toInt() and 0xFF
    if (jpeg.size < 4 || at(0) != 0xFF || at(1) != 0xD8) return emptyList()
    val found = ArrayList<Segment>()
    var i = 2
    while (i + 4 <= jpeg.size && at(i) == 0xFF && at(i + 1) != START_OF_SCAN) {
        val end = i + 2 + (at(i + 2) shl 8 or at(i + 3))
        if (end < i + 4 || end > jpeg.size) break
        found += Segment(at(i + 1), i, end)
        i = end
    }
    return found
}

/** [jpeg] with [view] written in it. Returned as it is when it is not a JPEG or the text does not fit. */
fun withModelView(jpeg: ByteArray, view: String): ByteArray {
    val text = (PREFIX + view).toByteArray()
    val length = text.size + 2
    if (jpeg.size < 4 || jpeg[0] != 0xFF.toByte() || jpeg[1] != 0xD8.toByte() || length > 0xFFFF) return jpeg
    // After the application segments, which readers expect right at the start.
    val at = segments(jpeg).takeWhile { it.marker in 0xE0..0xEF }.lastOrNull()?.end ?: 2
    val comment = byteArrayOf(0xFF.toByte(), COMMENT.toByte(), (length shr 8).toByte(), length.toByte()) + text
    return jpeg.copyOfRange(0, at) + comment + jpeg.copyOfRange(at, jpeg.size)
}

/** The point of view written in the picture, or null when it has none. */
fun modelViewOf(jpeg: ByteArray): String? = segments(jpeg).asSequence()
    .filter { it.marker == COMMENT }
    .map { String(jpeg, it.start + 4, it.end - it.start - 4) }
    .firstOrNull { it.startsWith(PREFIX) }
    ?.removePrefix(PREFIX)
