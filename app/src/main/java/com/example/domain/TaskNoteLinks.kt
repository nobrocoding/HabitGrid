package com.example.domain

import java.net.URI

data class ParsedNoteLink(
    val label: String,
    val url: String,
    val rawStart: Int,
    val rawEnd: Int
)

/**
 * Pure Kotlin parser & sanitizer for clickable hyperlinks inside Task notes.
 * Supports:
 * - Markdown links: `[Label](https://example.com)`
 * - Auto-detected URLs: `https://...`, `http://...`, `www....`
 *
 * Only safe `http://` and `https://` URLs are allowed.
 */
object TaskNoteLinks {
    private val MARKDOWN_LINK_REGEX = Regex("""\[([^\]]+)\]\(([^)\s]+)\)""")
    private val BARE_URL_REGEX = Regex("""\b((?:https?://|www\.)[^\s<>()\[\]]+)""", RegexOption.IGNORE_CASE)
    private val TRAILING_PUNCT = charArrayOf('.', ',', ';', ':', '!', '?')

    fun normalizeSafeHttpUrl(raw: String): String? {
        var value = raw.trim()
        if (value.isEmpty()) return null
        if (value.startsWith("www.", ignoreCase = true)) {
            value = "https://$value"
        }
        val lower = value.lowercase()
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            return null
        }
        val uri = runCatching { URI(value) }.getOrNull() ?: return null
        val host = uri.host?.takeIf { it.isNotBlank() } ?: return null
        if (!host.contains('.')) return null
        return value
    }

    fun parseNoteLinks(notes: String): List<ParsedNoteLink> {
        if (notes.isBlank()) return emptyList()
        val results = mutableListOf<ParsedNoteLink>()
        val occupiedRanges = mutableListOf<IntRange>()

        for (match in MARKDOWN_LINK_REGEX.findAll(notes)) {
            val label = match.groupValues[1].trim()
            val safeUrl = normalizeSafeHttpUrl(match.groupValues[2]) ?: continue
            results.add(
                ParsedNoteLink(
                    label = label.ifEmpty { displayLabelForUrl(safeUrl) },
                    url = safeUrl,
                    rawStart = match.range.first,
                    rawEnd = match.range.last + 1
                )
            )
            occupiedRanges.add(match.range)
        }

        for (match in BARE_URL_REGEX.findAll(notes)) {
            if (occupiedRanges.any { match.range.first <= it.last && match.range.last >= it.first }) {
                continue
            }
            var rawUrl = match.groupValues[1]
            while (rawUrl.isNotEmpty() && rawUrl.last() in TRAILING_PUNCT) {
                rawUrl = rawUrl.dropLast(1)
            }
            val safeUrl = normalizeSafeHttpUrl(rawUrl) ?: continue
            val endIdx = match.range.first + rawUrl.length
            results.add(
                ParsedNoteLink(
                    label = displayLabelForUrl(safeUrl),
                    url = safeUrl,
                    rawStart = match.range.first,
                    rawEnd = endIdx
                )
            )
        }

        return results.sortedBy { it.rawStart }
    }

    fun hasLinks(notes: String): Boolean = parseNoteLinks(notes).isNotEmpty()

    fun displayLabelForUrl(url: String): String {
        val host = runCatching { URI(url).host?.removePrefix("www.") }.getOrNull()
        return host?.takeIf { it.isNotBlank() } ?: url
    }
}
