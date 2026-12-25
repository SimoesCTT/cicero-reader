package com.simoesctt.cicero

import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.zip.InflaterInputStream
import java.util.zip.ZipInputStream

data class Chapter(val title: String, val text: String)
data class Book(val title: String, val chapters: List<Chapter>) {
    val totalChars: Int get() = chapters.sumOf { it.text.length }
    /** Rough narration minutes at ~900 characters per minute. */
    val approxMinutes: Int get() = (totalChars / 900).coerceAtLeast(1)
}

/** EPUB / plain text / basic PDF import. Fully on-device, no network. */
object BookParser {

    fun parse(name: String, bytes: ByteArray): Book {
        val lower = name.lowercase()
        return when {
            lower.endsWith(".epub") -> parseEpub(name, bytes)
            lower.endsWith(".pdf") -> parsePdf(name, bytes)
            else -> parseText(name, String(bytes, Charsets.UTF_8))
        }
    }

    fun parseText(name: String, raw: String): Book {
        val title = name.substringBeforeLast('.').replace('_', ' ').replace('-', ' ')
            .trim().ifEmpty { "Untitled" }
        return Book(title, splitChapters(raw))
    }

    /** Split on chapter headings; fall back to ~6000-char parts. */
    fun splitChapters(raw: String): List<Chapter> {
        val text = raw.replace("\r\n", "\n").trim()
        if (text.isEmpty()) return listOf(Chapter("Chapter 1", ""))
        val heading = Regex(
            "(?im)^[ \\t]*(chapter|part|book|bab)\\s+([0-9]+|[ivxlcdm]+)\\b[^\\n]{0,80}$"
        )
        val matches = heading.findAll(text).toList()
        if (matches.size >= 2) {
            val chapters = mutableListOf<Chapter>()
            val preface = text.substring(0, matches[0].range.first).trim()
            if (preface.length > 200) chapters.add(Chapter("Preface", preface))
            for ((i, m) in matches.withIndex()) {
                val start = m.range.first
                val end = if (i + 1 < matches.size) matches[i + 1].range.first else text.length
                val body = text.substring(start, end).trim()
                chapters.add(Chapter(m.value.trim().take(80), body))
            }
            return chapters.filter { it.text.isNotBlank() }
        }
        val parts = mutableListOf<Chapter>()
        var i = 0
        var n = 1
        while (i < text.length) {
            var end = minOf(i + 6000, text.length)
            if (end < text.length) {
                val cut = text.lastIndexOf("\n\n", end)
                if (cut > i + 2000) end = cut
            }
            parts.add(Chapter("Part $n", text.substring(i, end).trim()))
            i = end
            n++
        }
        return parts.filter { it.text.isNotBlank() }
            .ifEmpty { listOf(Chapter("Chapter 1", text)) }
    }

    fun parseEpub(name: String, bytes: ByteArray): Book {
        val entries = LinkedHashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var e = zip.nextEntry
            while (e != null) {
                if (!e.isDirectory) entries[e.name] = zip.readBytes()
                e = zip.nextEntry
            }
        }
        var title = name.substringBeforeLast('.').replace('_', ' ').trim()
        // Find OPF via container.xml, else any .opf
        var opfPath: String? = null
        entries["META-INF/container.xml"]?.let { c ->
            val s = String(c, Charsets.UTF_8)
            opfPath = Regex("full-path=\"([^\"]+)\"").find(s)?.groupValues?.get(1)
        }
        if (opfPath == null) opfPath = entries.keys.firstOrNull { it.lowercase().endsWith(".opf") }
        val ordered = mutableListOf<String>()
        if (opfPath != null && entries.containsKey(opfPath)) {
            val opf = String(entries[opfPath]!!, Charsets.UTF_8)
            Regex("<dc:title[^>]*>([^<]+)</dc:title>").find(opf)?.let {
                title = decodeEntities(it.groupValues[1]).trim().ifEmpty { title }
            }
            val base = opfPath.substringBeforeLast('/', "")
            val manifest = HashMap<String, String>()
            for (m in Regex("<item\\b[^>]*>").findAll(opf)) {
                val tag = m.value
                val id = Regex("id=\"([^\"]+)\"").find(tag)?.groupValues?.get(1)
                val href = Regex("href=\"([^\"]+)\"").find(tag)?.groupValues?.get(1)
                if (id != null && href != null) manifest[id] = href
            }
            for (m in Regex("<itemref\\b[^>]*idref=\"([^\"]+)\"").findAll(opf)) {
                val href = manifest[m.groupValues[1]] ?: continue
                val path = if (base.isEmpty()) href else "$base/$href"
                ordered.add(path)
            }
        }
        if (ordered.isEmpty()) {
            ordered.addAll(entries.keys.filter {
                it.lowercase().endsWith(".xhtml") || it.lowercase().endsWith(".html") ||
                    it.lowercase().endsWith(".htm")
            }.sorted())
        }
        val chapters = mutableListOf<Chapter>()
        for (path in ordered) {
            val data = entries[path] ?: entries.entries.firstOrNull {
                it.key.endsWith(path.substringAfterLast('/'))
            }?.value ?: continue
            val html = String(data, Charsets.UTF_8)
            val text = htmlToText(html)
            if (text.length < 40) continue
            val heading = Regex("(?is)<h[12][^>]*>(.*?)</h[12]>").find(html)
                ?.let { htmlToText(it.groupValues[1]).trim() }
            val chTitle = heading?.takeIf { it.isNotEmpty() }
                ?: text.lineSequence().firstOrNull { it.isNotBlank() }?.take(80)
                ?: "Chapter ${chapters.size + 1}"
            chapters.add(Chapter(chTitle, text))
        }
        if (chapters.isEmpty()) throw IllegalArgumentException("No readable chapters found in this EPUB.")
        return Book(title.ifEmpty { "Untitled" }, chapters)
    }

    /** Basic PDF text extraction: FlateDecode streams, Tj/TJ operators. */
    fun parsePdf(name: String, bytes: ByteArray): Book {
        val title = name.substringBeforeLast('.').replace('_', ' ').trim().ifEmpty { "Untitled" }
        val sb = StringBuilder()
        var idx = 0
        val marker = "stream".toByteArray(Charsets.ISO_8859_1)
        while (true) {
            val s = indexOf(bytes, marker, idx)
            if (s < 0) break
            var start = s + marker.size
            if (start < bytes.size && bytes[start] == '\r'.code.toByte()) start++
            if (start < bytes.size && bytes[start] == '\n'.code.toByte()) start++
            val endMarker = "endstream".toByteArray(Charsets.ISO_8859_1)
            val e = indexOf(bytes, endMarker, start)
            if (e < 0) break
            val chunk = bytes.copyOfRange(start, e)
            val inflated = try {
                InflaterInputStream(ByteArrayInputStream(chunk)).readBytes()
            } catch (_: Exception) {
                chunk
            }
            sb.append(pdfStreamText(String(inflated, Charsets.ISO_8859_1))).append("\n\n")
            idx = e + endMarker.size
        }
        val text = sb.toString().replace(Regex("[ \\t]+"), " ").trim()
        if (text.length < 40) {
            throw IllegalArgumentException(
                "No extractable text in this PDF (it may be scanned images). " +
                    "EPUB or text files work best in Cicero."
            )
        }
        return Book(title, splitChapters(text))
    }

    private fun pdfStreamText(s: String): String {
        val out = StringBuilder()
        // (text) Tj  and  [(a) 10 (b)] TJ
        for (m in Regex("\\((?:\\\\.|[^\\\\()])*\\)\\s*Tj").findAll(s)) {
            out.append(unescapePdf(m.value.substring(1, m.value.lastIndexOf(')')))).append(' ')
        }
        for (m in Regex("\\[((?:\\\\.|[^\\]])*)\\]\\s*TJ").findAll(s)) {
            for (p in Regex("\\((?:\\\\.|[^\\\\()])*\\)").findAll(m.groupValues[1])) {
                out.append(unescapePdf(p.value.substring(1, p.value.length - 1)))
            }
            out.append(' ')
        }
        return out.toString()
    }

    private fun unescapePdf(s: String): String =
        s.replace("\\(", "(").replace("\\)", ")").replace("\\\\", "\\")
            .replace("\\n", "\n").replace("\\r", " ")

    private fun indexOf(hay: ByteArray, needle: ByteArray, from: Int): Int {
        outer@ for (i in from..hay.size - needle.size) {
            for (j in needle.indices) if (hay[i + j] != needle[j]) continue@outer
            return i
        }
        return -1
    }

    fun htmlToText(html: String): String {
        var s = html
        s = s.replace(Regex("(?is)<(script|style)[^>]*>.*?</\\1>"), " ")
        s = s.replace(Regex("(?i)</(p|div|h[1-6]|li|tr|blockquote)>"), "\n\n")
        s = s.replace(Regex("(?i)<br[^>]*>"), "\n")
        s = s.replace(Regex("(?s)<[^>]+>"), " ")
        s = decodeEntities(s)
        return s.replace(Regex("[ \\t\\u00A0]+"), " ")
            .replace(Regex("\n{3,}"), "\n\n").trim()
    }

    fun decodeEntities(s: String): String {
        var out = s.replace("&nbsp;", " ").replace("&amp;", "&")
            .replace("&lt;", "<").replace("&gt;", ">")
            .replace("&quot;", "\"").replace("&apos;", "'")
            .replace("&mdash;", "—").replace("&ndash;", "–")
            .replace("&hellip;", "…")
        out = Regex("&#(\\d+);").replace(out) {
            it.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: ""
        }
        out = Regex("&#x([0-9a-fA-F]+);").replace(out) {
            it.groupValues[1].toIntOrNull(16)?.toChar()?.toString() ?: ""
        }
        return out
    }

    /** Sentence-sized chunks for narration, each under [max] characters. */
    fun chunks(text: String, max: Int = 900): List<String> {
        val clean = text.replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) return emptyList()
        val sentences = Regex("(?<=[.!?…])\\s+").split(clean)
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        for (sentence in sentences) {
            var s = sentence.trim()
            while (s.length > max) {
                val cut = s.lastIndexOf(' ', max).takeIf { it > 200 } ?: max
                if (cur.isNotEmpty()) { out.add(cur.toString()); cur.clear() }
                out.add(s.substring(0, cut).trim())
                s = s.substring(cut).trim()
            }
            if (cur.length + s.length + 1 > max && cur.isNotEmpty()) {
                out.add(cur.toString()); cur.clear()
            }
            if (cur.isNotEmpty()) cur.append(' ')
            cur.append(s)
        }
        if (cur.isNotEmpty()) out.add(cur.toString())
        return out.filter { it.isNotBlank() }
    }
}
