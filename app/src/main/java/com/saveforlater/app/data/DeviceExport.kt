package com.saveforlater.app.data

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Where a copy of a saved file ends up on the phone. */
enum class SavedWhere { GALLERY, DOWNLOADS }

/** The folder (and gallery album) the copies go into. */
const val EXPORT_FOLDER = "Mind Me"

/**
 * The type a copy is declared with. It follows the file's extension: Android renames a file whose declared type does not
 * match it (a .md would become .md.txt). [byExtension] is what the system knows about the extension.
 */
fun exportMime(byExtension: String?, stored: String?): String =
    byExtension
        ?: stored?.takeIf { it.startsWith("image/") || it.startsWith("video/") }
        ?: "application/octet-stream"

/** Pictures and videos belong to the gallery; everything else to the downloads. */
fun goesToGallery(kind: ItemKind, mime: String): Boolean =
    (kind == ItemKind.IMAGE && mime.startsWith("image/")) || (kind == ItemKind.VIDEO && mime.startsWith("video/"))

/** "photo.jpg", or "photo (1).jpg" and so on while the name is taken. */
fun freeName(name: String, taken: (String) -> Boolean): String {
    if (!taken(name)) return name
    val dot = name.lastIndexOf('.').takeIf { it > 0 } ?: name.length
    var n = 1
    while (true) {
        val candidate = "${name.substring(0, dot)} ($n)${name.substring(dot)}"
        if (!taken(candidate)) return candidate
        n++
    }
}

/** Copies saved files out of the app's private storage, where the gallery and the other apps can see them. */
class DeviceExport(private val context: Context) {

    /** Returns where the copy went, or null when the file is not here or could not be written. */
    suspend fun save(item: ItemEntity): SavedWhere? = withContext(Dispatchers.IO) {
        val source = item.filePath?.let(::File)?.takeIf { it.isFile } ?: return@withContext null
        val mime = exportMime(MimeTypeMap.getSingleton().getMimeTypeFromExtension(source.extension.lowercase()), item.mime)
        val wanted = if (goesToGallery(item.kind, mime)) SavedWhere.GALLERY else SavedWhere.DOWNLOADS
        // A picture or video the gallery refuses still gets saved, among the downloads.
        listOf(wanted, SavedWhere.DOWNLOADS).distinct().firstOrNull { where ->
            runCatching { copy(source, mime, where) }.isSuccess
        }
    }

    private fun copy(source: File, mime: String, where: SavedWhere) {
        val top = if (where == SavedWhere.GALLERY) Environment.DIRECTORY_DCIM else Environment.DIRECTORY_DOWNLOADS
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val volume = MediaStore.VOLUME_EXTERNAL_PRIMARY
            val collection = when {
                where == SavedWhere.DOWNLOADS -> MediaStore.Downloads.getContentUri(volume)
                mime.startsWith("video/") -> MediaStore.Video.Media.getContentUri(volume)
                else -> MediaStore.Images.Media.getContentUri(volume)
            }
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, source.name)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "$top/$EXPORT_FOLDER")
                // Hidden from other apps until it is complete.
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(collection, values) ?: error("Cannot create ${source.name}")
            try {
                val output = resolver.openOutputStream(uri) ?: error("Cannot write ${source.name}")
                output.use { out -> source.inputStream().use { it.copyTo(out) } }
                resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
        } else {
            // Android 8 and 9: a plain file in the shared folder, then the gallery is told about it.
            @Suppress("DEPRECATION")
            val folder = File(Environment.getExternalStoragePublicDirectory(top), EXPORT_FOLDER).apply { mkdirs() }
            val target = File(folder, freeName(source.name) { File(folder, it).exists() })
            try {
                source.copyTo(target)
            } catch (e: Exception) {
                target.delete()
                throw e
            }
            MediaScannerConnection.scanFile(context, arrayOf(target.absolutePath), arrayOf(mime), null)
        }
    }
}
