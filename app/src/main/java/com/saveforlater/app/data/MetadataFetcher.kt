package com.saveforlater.app.data

import java.net.URI
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document

data class LinkMetadata(
    val title: String?,
    val description: String?,
    val imageUrl: String?,
    val siteName: String?,
    val faviconUrl: String?,
    val isVideo: Boolean,
    /** Who made the video or post, for example "@name" or a channel name. */
    val author: String? = null,
    /** Length of the video or song, when the site says it. */
    val durationMs: Long? = null,
)

/**
 * Reads what a link's site tells everyone who asks (Open Graph / Twitter card tags, and for a few sites their
 * official embed service or the data in the public page) so a saved link gets a title, a picture and an author.
 * It always identifies itself as this app and never tries to get past a login.
 */
class MetadataFetcher {

    /** Plain-http links are tried over https, since cleartext traffic is blocked in this app. */
    suspend fun fetch(url: String): LinkMetadata? = withContext(Dispatchers.IO) {
        val secureUrl = if (url.startsWith("http://", ignoreCase = true)) "https://" + url.substring(7) else url
        val host = runCatching { URI(secureUrl).host }.getOrNull().orEmpty().removePrefix("www.").removePrefix("m.")

        val special = runCatching {
            when {
                host == "youtube.com" || host.endsWith(".youtube.com") || host == "youtu.be" ->
                    oEmbed("https://www.youtube.com/oembed?format=json&url=", secureUrl, "YouTube")?.let { it.copy(durationMs = youTubeDuration(secureUrl)) }
                host == "vimeo.com" -> oEmbed("https://vimeo.com/api/oembed.json?url=", secureUrl, "Vimeo")
                host.endsWith("tiktok.com") -> tikTok(secureUrl)
                else -> null
            }
        }.getOrNull()
        if (special != null) return@withContext special

        runCatching {
            val doc = Jsoup.connect(secureUrl)
                .userAgent(USER_AGENT)
                .timeout(TIMEOUT_MS)
                .followRedirects(true)
                .maxBodySize(MAX_BODY_BYTES)
                .get()
            parse(doc)
        }.getOrNull()
    }

    /** The site's official embed service: title, author and picture for a video link. */
    private fun oEmbed(endpoint: String, url: String, site: String): LinkMetadata? {
        val body = Jsoup.connect(endpoint + URLEncoder.encode(url, "UTF-8"))
            .userAgent(USER_AGENT)
            .timeout(TIMEOUT_MS)
            .ignoreContentType(true)
            .execute()
            .body()
        val json = JSONObject(body)
        val title = json.optString("title").takeIf { it.isNotBlank() } ?: return null
        return LinkMetadata(
            title = title,
            description = null,
            imageUrl = json.optString("thumbnail_url").takeIf { it.isNotBlank() },
            siteName = site,
            faviconUrl = "https://${URI(url).host}/favicon.ico",
            isVideo = true,
            author = json.optString("author_name").takeIf { it.isNotBlank() },
            // Vimeo says it here, in seconds; YouTube does not.
            durationMs = secondsDurationMs(json.optString("duration")),
        )
    }

    /** YouTube writes the length of a video only in its page. Null when the page does not give it. */
    private fun youTubeDuration(url: String): Long? = runCatching {
        // YouTube Music shows the same videos; its own page does not carry the length.
        val page = url.replace("://music.youtube.com", "://www.youtube.com")
        val doc = Jsoup.connect(page).userAgent(USER_AGENT).timeout(TIMEOUT_MS).followRedirects(true).maxBodySize(MAX_BODY_BYTES).get()
        parse(doc).durationMs
    }.getOrNull()

    /**
     * TikTok pages carry the video's details (caption, author, cover) as data inside the public page, which is
     * what TikTok sends to anyone who opens the link. The cover address expires, so the caller saves the picture.
     */
    private fun tikTok(url: String): LinkMetadata? {
        val doc = Jsoup.connect(url)
            .userAgent(USER_AGENT)
            .timeout(TIMEOUT_MS)
            .followRedirects(true)
            .maxBodySize(MAX_BODY_BYTES * 2)
            .get()
        val raw = doc.selectFirst("script#__UNIVERSAL_DATA_FOR_REHYDRATION__")?.data() ?: return null
        // The desktop page and the mobile share page keep the same data under two different names.
        val scope = JSONObject(raw).optJSONObject("__DEFAULT_SCOPE__") ?: return null
        val item = listOf("webapp.video-detail", "webapp.reflow.video.detail")
            .firstNotNullOfOrNull { scope.optJSONObject(it)?.optJSONObject("itemInfo")?.optJSONObject("itemStruct") }
            ?: return null
        val caption = item.optString("desc").trim()
        val authorId = item.optJSONObject("author")?.optString("uniqueId")?.takeIf { it.isNotBlank() }
        val video = item.optJSONObject("video")
        val cover = video?.optString("originCover")?.takeIf { it.isNotBlank() }
            ?: video?.optString("cover")?.takeIf { it.isNotBlank() }
        val title = caption.lineSequence().firstOrNull()?.take(100)?.takeIf { it.isNotBlank() }
            ?: authorId?.let { "@$it" }
            ?: return null
        return LinkMetadata(
            title = title,
            description = caption.takeIf { it.isNotBlank() },
            imageUrl = cover,
            siteName = "TikTok",
            faviconUrl = "https://www.tiktok.com/favicon.ico",
            isVideo = true,
            author = authorId?.let { "@$it" },
            durationMs = secondsDurationMs(video?.optString("duration")),
        )
    }

    internal fun parse(doc: Document): LinkMetadata {
        fun meta(vararg keys: String): String? = keys.firstNotNullOfOrNull { key ->
            doc.selectFirst("meta[property=\"$key\"], meta[name=\"$key\"]")
                ?.attr("content")?.trim()?.takeIf { it.isNotEmpty() }
        }

        val base = doc.location().ifBlank { null }
        fun absolute(ref: String?): String? {
            if (ref.isNullOrBlank()) return null
            return runCatching { if (base != null) URI(base).resolve(ref.trim()).toString() else ref }.getOrNull()
        }

        val title = meta("og:title", "twitter:title") ?: doc.title().trim().takeIf { it.isNotEmpty() }
        val description = meta("og:description", "twitter:description", "description")
        val image = absolute(meta("og:image", "og:image:url", "twitter:image"))
        val site = meta("og:site_name")
        val favicon = absolute(doc.selectFirst("link[rel~=(?i)icon]")?.attr("href"))
            ?: absolute("/favicon.ico")

        val host = base?.let { runCatching { URI(it).host }.getOrNull() }.orEmpty()
        val path = base?.let { runCatching { URI(it).path }.getOrNull() }.orEmpty()
        val isVideo = meta("og:type")?.contains("video", ignoreCase = true) == true ||
            meta("og:video", "og:video:url") != null ||
            VIDEO_HOSTS.any { host.endsWith(it) } ||
            (host.endsWith("instagram.com") && (path.contains("/reel") || path.contains("/tv/")))

        val duration = secondsDurationMs(meta("music:duration", "video:duration", "og:video:duration"))
            ?: isoDurationMs(doc.selectFirst("meta[itemprop=duration]")?.attr("content"))

        return LinkMetadata(title, description, image, site, favicon, isVideo, author = meta("author"), durationMs = duration)
    }

    internal companion object {
        const val TIMEOUT_MS = 10_000
        const val MAX_BODY_BYTES = 2_000_000
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/124.0 Mobile Safari/537.36 SaveForLaterPreview/0.1"
        val VIDEO_HOSTS = listOf("youtube.com", "youtu.be", "tiktok.com", "vimeo.com", "twitch.tv")

        /** Titles that only say which site we reached (a login or consent page), never what the link is about. */
        private val GENERIC_TITLES = listOf(
            "tiktok - make your day", "instagram", "threads", "login • instagram", "log in • instagram",
            "before you continue to youtube", "prima di continuare su youtube", "before you continue", "prima di continuare", "youtube", "vimeo",
        )

        fun isGenericTitle(title: String): Boolean = title.trim().lowercase() in GENERIC_TITLES
    }
}
