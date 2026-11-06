package com.saveforlater.app.util

import java.net.URI

/** Returns the trimmed text when it is a well-formed http(s) URL with a host, otherwise null. */
fun normalizeUrl(raw: String): String? {
    val text = raw.trim()
    if (text.isEmpty() || text.any { it.isWhitespace() }) return null
    val uri = runCatching { URI(text) }.getOrNull() ?: return null
    val scheme = uri.scheme?.lowercase()
    if (scheme != "http" && scheme != "https") return null
    if (uri.host.isNullOrBlank()) return null
    return text
}

/** Host without a leading "www.", used as a fallback site name. */
fun hostOf(url: String?): String? =
    url?.let { runCatching { URI(it).host }.getOrNull() }?.removePrefix("www.")

/** Letter shown on the placeholder thumbnail: the title's first letter, or the site's when the title is just the URL. */
fun placeholderInitial(title: String, url: String?, site: String): String {
    val source = if (title.isBlank() || title == url) site else title
    return source.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?"
}

private val URL_IN_TEXT = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)

/** First http(s) URL inside shared text (apps often send "Title https://…"), without trailing punctuation. */
fun extractFirstUrl(text: String): String? =
    URL_IN_TEXT.find(text)?.value?.trimEnd('.', ',', ';', ')', ']', '!', '?')?.let { normalizeUrl(it) }

/**
 * The links of a text that is a list of links, one per line (the format used when several saves are
 * shared from this app). A single first line without a link is accepted as a title, as in a shared
 * collection. Returns null for anything else, including a single link, so normal sharing is unchanged.
 */
fun extractLinkList(text: String): List<String>? {
    val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
    val links = lines.mapNotNull { line -> normalizeUrl(line.trimEnd('.', ',', ';')) }
    val others = lines.size - links.size
    val titleOnly = others == 0 || (others == 1 && normalizeUrl(lines.first().trimEnd('.', ',', ';')) == null)
    if (!titleOnly) return null
    val unique = links.distinct()
    return unique.takeIf { it.size >= 2 }
}
