package com.saveforlater.app.data

import com.saveforlater.app.util.withModelView
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.saveforlater.app.util.kindFor
import com.saveforlater.app.util.mimeFromName
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What the share sheet knows about a shared file before it is copied. */
data class SharedFile(val uri: Uri, val name: String, val mime: String?, val size: Long?)

data class StoredFile(
    val path: String,
    val name: String,
    val mime: String,
    val size: Long,
    val kind: ItemKind,
    /** Local preview image: the picture itself, or a generated frame / first page. Null for other files. */
    val thumbnailPath: String?,
)

/**
 * Keeps saved files in the app's private storage (filesDir/items/<item id>/), so they survive the
 * original being deleted from the gallery or downloads, and builds previews for them.
 */
class FileStore(private val context: Context) {

    private val root = File(context.filesDir, "items")

    fun describe(uri: Uri, hintMime: String?): SharedFile {
        var name: String? = null
        var size: Long? = null
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIndex >= 0) name = cursor.getString(nameIndex)
                    if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
                }
            }
        }
        val resolvedName = name ?: uri.lastPathSegment ?: "file"
        val mime = context.contentResolver.getType(uri)?.takeIf { it != "application/octet-stream" }
            ?: hintMime?.takeIf { it != "*/*" && it != "application/octet-stream" }
            ?: mimeFromName(resolvedName)
        return SharedFile(uri, resolvedName, mime, size)
    }

    /** Copies the shared content into private storage and prepares its preview. */
    suspend fun import(file: SharedFile, itemId: String): StoredFile = withContext(Dispatchers.IO) {
        val dir = File(root, itemId).apply { mkdirs() }
        val target = File(dir, sanitize(file.name))
        val input = context.contentResolver.openInputStream(file.uri)
            ?: error("Cannot read ${file.uri}")
        input.use { source -> target.outputStream().use { source.copyTo(it) } }

        val mime = file.mime ?: mimeFromName(file.name) ?: "application/octet-stream"
        val kind = kindFor(mime, file.name)
        val thumb = when (kind) {
            ItemKind.IMAGE -> target.absolutePath
            ItemKind.VIDEO -> videoFrame(target, File(dir, THUMB_NAME))
            ItemKind.PDF -> pdfFirstPage(target, File(dir, THUMB_NAME))
            else -> null
        }
        StoredFile(target.absolutePath, file.name, mime, target.length(), kind, thumb)
    }

    /**
     * Downloads a link's preview picture into private storage, so it stays after the site's address expires
     * and works offline. Only https addresses are fetched. Returns the local path, or null when it fails.
     */
    suspend fun downloadPreview(itemId: String, imageUrl: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            if (!imageUrl.startsWith("https://", ignoreCase = true)) return@runCatching null
            val dir = File(root, itemId).apply { mkdirs() }
            val out = File(dir, "preview.jpg")
            val connection = (java.net.URL(imageUrl).openConnection() as java.net.HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("User-Agent", MetadataFetcher.USER_AGENT)
            }
            try {
                if (connection.responseCode != 200) return@runCatching null
                // Pictures are kept at preview size: decode with a sampling step so a huge original does not fill memory.
                val bytes = connection.inputStream.use { it.readBytes() }
                val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= THUMB_MAX * 2) sample *= 2
                val bitmap = android.graphics.BitmapFactory.decodeByteArray(
                    bytes, 0, bytes.size, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample },
                ) ?: return@runCatching null
                save(scaled(bitmap), out)
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
    }

    /**
     * The picture the 3D viewer took of a model, with the point of view it was taken from if the user chose it.
     * Returns its path, or null when it is not a picture.
     */
    suspend fun saveModelPreview(itemId: String, picture: ByteArray, view: String?): String? = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = android.graphics.BitmapFactory.decodeByteArray(picture, 0, picture.size) ?: return@runCatching null
            val dir = File(root, itemId).apply { mkdirs() }
            // A new name each time, so that nothing keeps showing the picture it had read under the old one.
            val out = File(dir, "model-${System.currentTimeMillis()}.jpg")
            save(scaled(bitmap), out)
            if (view != null) out.writeBytes(withModelView(out.readBytes(), view))
            out.absolutePath
        }.getOrNull()
    }

    /** Deletes a preview picture that is no longer used. Files outside the app's folder and those in [keep] stay. */
    fun dropPreview(path: String?, keep: List<String> = emptyList()) {
        if (path == null || path in keep) return
        val file = File(path)
        if (file.startsWith(root)) file.delete()
    }

    fun deleteAll() {
        root.deleteRecursively()
    }

    fun delete(itemId: String) {
        File(root, itemId).deleteRecursively()
    }

    /** Content URI that other apps can read through the app's FileProvider. */
    fun uriFor(path: String): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.files", File(path))

    private fun sanitize(name: String): String =
        name.replace(Regex("[\\\\/:*?\"<>|\\u0000]"), "_").take(120).ifBlank { "file" }

    private fun videoFrame(video: File, out: File): String? = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(video.absolutePath)
            val frame = retriever.getFrameAtTime(1_000_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0)
            frame?.let { save(scaled(it), out) }
        } finally {
            retriever.release()
        }
    }.getOrNull()

    private fun pdfFirstPage(pdf: File, out: File): String? = runCatching {
        ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { renderer ->
                if (renderer.pageCount == 0) return@runCatching null
                renderer.openPage(0).use { page ->
                    val width = THUMB_MAX
                    val height = (width * page.height.toFloat() / page.width).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    Canvas(bitmap).drawColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    save(bitmap, out)
                }
            }
        }
    }.getOrNull()

    private fun scaled(bitmap: Bitmap): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= THUMB_MAX) return bitmap
        val ratio = THUMB_MAX.toFloat() / longest
        return Bitmap.createScaledBitmap(bitmap, (bitmap.width * ratio).toInt(), (bitmap.height * ratio).toInt(), true)
    }

    private fun save(bitmap: Bitmap, out: File): String {
        out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 82, it) }
        return out.absolutePath
    }

    private companion object {
        const val THUMB_NAME = "thumb.jpg"
        const val THUMB_MAX = 640
    }
}
