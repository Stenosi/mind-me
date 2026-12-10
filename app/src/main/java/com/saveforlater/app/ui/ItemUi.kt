package com.saveforlater.app.ui

import com.saveforlater.app.util.viewableModelType
import androidx.annotation.StringRes

import com.saveforlater.app.R
import com.saveforlater.app.util.s

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContactPhone
import androidx.compose.material.icons.outlined.CoPresent
import androidx.compose.material.icons.outlined.FontDownload
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Polyline
import androidx.compose.material.icons.outlined.TableView
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import coil.decode.BitmapFactoryDecoder
import coil.request.ImageRequest
import com.saveforlater.app.data.ItemEntity
import com.saveforlater.app.data.ItemKind
import com.saveforlater.app.data.Repository
import com.saveforlater.app.util.formatSize
import com.saveforlater.app.util.hostOf
import java.io.File

/** Image to show for an item: a local file (picture, video frame, PDF page) or a remote preview. */
fun ItemEntity.previewModel(): Any? = thumbnailLocal?.let { File(it) } ?: thumbnailUrl

/** Like [previewModel], but a GIF is decoded as a still frame: grids stay calm, only an opened GIF plays. */
@Composable
fun ItemEntity.stillPreview(): Any? {
    val model = previewModel() ?: return null
    if (!isGif) return model
    val context = LocalContext.current
    return remember(model) {
        ImageRequest.Builder(context).data(model).decoderFactory(BitmapFactoryDecoder.Factory()).build()
    }
}

/** Families recognisable enough to put their own icon in place of the generic one of the kind. */
private val OWN_PLACEHOLDER = setOf(
    FileGroup.SPREADSHEETS, FileGroup.PRESENTATIONS, FileGroup.ARCHIVES, FileGroup.MODELS_3D, FileGroup.EBOOKS,
    FileGroup.CODE_DATA, FileGroup.FONTS, FileGroup.VECTOR_DESIGN, FileGroup.CALENDAR, FileGroup.CONTACTS, FileGroup.APPS,
)

/** The icon shown in place of a missing preview: the one of the file's family when it has a telling one. */
fun ItemEntity.placeholderIcon(): ImageVector {
    if (viewableModelType(filePath) != null) return Icons.Outlined.ViewInAr
    if (kind == ItemKind.LINK || kind == ItemKind.TEXT) return kind.icon()
    return fileGroup().takeIf { it in OWN_PLACEHOLDER }?.icon ?: kind.icon()
}

fun ItemKind.icon(): ImageVector = when (this) {
    ItemKind.LINK -> Icons.Outlined.Link
    ItemKind.IMAGE -> Icons.Outlined.Image
    ItemKind.VIDEO -> Icons.Outlined.VideoFile
    ItemKind.PDF -> Icons.Outlined.PictureAsPdf
    ItemKind.DOCUMENT -> Icons.Outlined.Description
    ItemKind.AUDIO -> Icons.Outlined.AudioFile
    ItemKind.TEXT -> Icons.Outlined.Notes
    ItemKind.FILE -> Icons.Outlined.InsertDriveFile
}

fun ItemKind.label(): String = when (this) {
    ItemKind.LINK -> s(R.string.link)
    ItemKind.IMAGE -> s(R.string.image)
    ItemKind.VIDEO -> s(R.string.video)
    ItemKind.PDF -> s(R.string.pdf)
    ItemKind.DOCUMENT -> s(R.string.document)
    ItemKind.AUDIO -> s(R.string.audio)
    ItemKind.TEXT -> s(R.string.text)
    ItemKind.FILE -> s(R.string.file)
}

/** Links and notes are identified by a letter; everything else by its kind icon. */
val ItemEntity.usesLetterPlaceholder: Boolean
    get() = kind == ItemKind.LINK || kind == ItemKind.TEXT

/** A link with no preview picture but with the site's icon: the icon becomes its cover. */
val ItemEntity.usesSiteCover: Boolean
    get() = kind == ItemKind.LINK && favicon != null && previewModel() == null

val ItemEntity.isVideo: Boolean
    get() = kind == ItemKind.VIDEO || mime == Repository.MIME_VIDEO_LINK

/** A picture the app can show. Drawings saved as images before they became plain files are not. */
val ItemEntity.isDrawablePicture: Boolean
    get() = kind == ItemKind.IMAGE && fileGroup() != FileGroup.VECTOR_DESIGN

val ItemEntity.isGif: Boolean
    get() = kind == ItemKind.IMAGE && mime.equals("image/gif", ignoreCase = true)

/** Name of the kind shown on cards and pages: a GIF says "GIF" instead of "Image". */
fun ItemEntity.kindLabel(): String = when {
    isGif -> s(R.string.gif)
    kind == ItemKind.PDF -> s(R.string.pdf)
    kind == ItemKind.LINK || kind == ItemKind.TEXT -> kind.label()
    else -> fileGroup().label
}

/** Second line on cards: the site for links, "Kind · size" for files. */
fun ItemEntity.subtitle(): String = when (kind) {
    ItemKind.LINK -> siteName ?: hostOf(url) ?: kind.label()
    ItemKind.TEXT -> kind.label()
    else -> listOfNotNull(kindLabel(), formatSize(size)).joinToString(" · ")
}

/** Families of local files that share one icon on the card's source line. A null icon means "draw the yellow dot". */
enum class FileGroup(val icon: ImageVector?, @StringRes private val labelRes: Int) {
    IMAGES(Icons.Outlined.Image, R.string.image),
    VIDEO_GIF(Icons.Outlined.PlayArrow, R.string.video),
    DOCUMENTS(Icons.Outlined.Description, R.string.document),
    SPREADSHEETS(Icons.Outlined.TableView, R.string.spreadsheet),
    PRESENTATIONS(Icons.Outlined.CoPresent, R.string.presentation),
    AUDIO(Icons.Outlined.MusicNote, R.string.audio),
    ARCHIVES(Icons.Outlined.FolderZip, R.string.archive),
    MODELS_3D(Icons.Outlined.ViewInAr, R.string.t_3d_model),
    EBOOKS(Icons.Outlined.AutoStories, R.string.e_book),
    CODE_DATA(Icons.Outlined.Code, R.string.code),
    FONTS(Icons.Outlined.FontDownload, R.string.font),
    VECTOR_DESIGN(Icons.Outlined.Polyline, R.string.design),
    CALENDAR(Icons.Outlined.CalendarToday, R.string.calendar),
    CONTACTS(Icons.Outlined.ContactPhone, R.string.contact),
    APPS(Icons.Outlined.Android, R.string.app),
    OTHER(null, R.string.file);

    val label: String get() = s(labelRes)
}

private val GROUP_EXTENSIONS: Map<FileGroup, Set<String>> = mapOf(
    FileGroup.SPREADSHEETS to setOf("xls", "xlsx", "ods", "csv", "tsv", "numbers"),
    FileGroup.PRESENTATIONS to setOf("ppt", "pptx", "odp", "key"),
    FileGroup.ARCHIVES to setOf("zip", "rar", "7z", "tar", "gz", "tgz"),
    FileGroup.MODELS_3D to setOf("glb", "gltf", "obj", "stl", "fbx", "usdz", "3ds", "blend", "bbmodel"),
    FileGroup.EBOOKS to setOf("epub", "mobi", "azw3", "azw"),
    FileGroup.CODE_DATA to setOf("json", "xml", "yaml", "yml", "md", "py", "js", "ts", "kt", "java", "c", "cpp", "h", "cs", "go", "rs", "rb", "php", "sh", "sql", "html", "css", "toml", "ini"),
    FileGroup.FONTS to setOf("ttf", "otf", "woff", "woff2"),
    FileGroup.VECTOR_DESIGN to setOf("svg", "ai", "eps", "psd", "fig", "sketch", "xd"),
    FileGroup.CALENDAR to setOf("ics", "ical"),
    FileGroup.CONTACTS to setOf("vcf", "vcard"),
    FileGroup.APPS to setOf("apk", "aab", "xapk"),
)

/** Group of a saved file, from its extension and type. Links have no group. */
fun ItemEntity.fileGroup(): FileGroup {
    val ext = (filePath ?: title).substringAfterLast('.', "").lowercase()
    val type = mime.orEmpty().lowercase()
    GROUP_EXTENSIONS.entries.firstOrNull { ext in it.value }?.let { return it.key }
    return when {
        kind == ItemKind.VIDEO || type == "image/gif" -> FileGroup.VIDEO_GIF
        kind == ItemKind.IMAGE -> FileGroup.IMAGES
        kind == ItemKind.AUDIO -> FileGroup.AUDIO
        "spreadsheet" in type || "ms-excel" in type -> FileGroup.SPREADSHEETS
        "presentation" in type || "ms-powerpoint" in type -> FileGroup.PRESENTATIONS
        type == "application/zip" -> FileGroup.ARCHIVES
        type.startsWith("model/") -> FileGroup.MODELS_3D
        type == "text/calendar" -> FileGroup.CALENDAR
        type == "text/x-vcard" || type == "text/vcard" -> FileGroup.CONTACTS
        type == "application/vnd.android.package-archive" -> FileGroup.APPS
        kind == ItemKind.PDF || kind == ItemKind.DOCUMENT -> FileGroup.DOCUMENTS
        else -> FileGroup.OTHER
    }
}

private const val INSTAGRAM_TITLE_MARK = " on Instagram: "
private val QUOTES = charArrayOf('"', '“', '”')

/**
 * The title as shown on screen. Instagram titles its posts "NAME on Instagram: "caption"", which repeats the site
 * and the author (both are shown next to the title anyway), so only the caption is shown. The stored title is not
 * changed, so search still sees the original.
 */
fun ItemEntity.displayTitle(): String {
    val raw = title.ifBlank { url.orEmpty() }
    val at = raw.indexOf(INSTAGRAM_TITLE_MARK)
    if (at < 0 || kind != ItemKind.LINK) return raw
    val caption = raw.substring(at + INSTAGRAM_TITLE_MARK.length).trim().trim(*QUOTES).trim().trimEnd('.', '…').trim()
    return caption.ifBlank { raw }
}
