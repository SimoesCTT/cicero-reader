package com.simoesctt.cicero

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class CiceroTest {
    @Test fun splitChaptersByHeading() {
        val text = "Chapter 1\n" + "Alpha speaks. ".repeat(40) +
            "\nChapter 2\n" + "Beta answers. ".repeat(40)
        val chapters = BookParser.splitChapters(text)
        assertEquals(2, chapters.size)
        assertTrue(chapters[0].title.contains("Chapter 1"))
    }
    @Test fun chunksRespectLimit() {
        val chunks = BookParser.chunks("Sentence one is here. ".repeat(200), 300)
        assertTrue(chunks.isNotEmpty())
        assertTrue(chunks.all { it.length <= 320 })
    }
    @Test fun htmlToTextStripsTags() {
        val text = BookParser.htmlToText("<h1>Title</h1><p>Hello &amp; welcome.</p>")
        assertTrue(text.contains("Hello & welcome."))
        assertFalse(text.contains("<p>"))
    }
    @Test fun epubRoundTrip() {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            fun add(name: String, body: String) {
                zip.putNextEntry(ZipEntry(name)); zip.write(body.toByteArray()); zip.closeEntry()
            }
            add("META-INF/container.xml", """<?xml version="1.0"?><container><rootfiles><rootfile full-path="OEBPS/content.opf"/></rootfiles></container>""")
            add("OEBPS/content.opf", """<package><metadata><dc:title>Test Book</dc:title></metadata><manifest><item id="c1" href="c1.xhtml"/></manifest><spine><itemref idref="c1"/></spine></package>""")
            add("OEBPS/c1.xhtml", "<html><body><h1>Chapter 1</h1><p>" + "Cicero speaks to the senate today. ".repeat(10) + "</p></body></html>")
        }
        val book = BookParser.parseEpub("test.epub", out.toByteArray())
        assertEquals("Test Book", book.title)
        assertEquals(1, book.chapters.size)
        assertTrue(book.chapters[0].text.contains("senate"))
    }
    @Test fun everyVoiceIsADistinctSpeaker() {
        assertEquals(53, Voices.all.size)
        val sids = Voices.all.map { Voices.speakerIds.getValue(it.id) }
        assertEquals("every voice must map to a distinct speaker", 53, sids.toSet().size)
        assertTrue(sids.all { it in 0..52 })
        // Picker: Orator first, then one entry per voice, all distinct sids
        // except The Orator deliberately shares George's base speaker.
        assertEquals(54, Voices.pickerLabels.size)
        assertEquals(Voices.speakerIds.getValue("bm_george"), Voices.sidAt(0))
        val pickerSids = (1 until Voices.pickerLabels.size).map { Voices.sidAt(it) }
        assertEquals(53, pickerSids.toSet().size)
    }
    @Test fun oratorIsDeepMaleDefault() {
        assertEquals("the_orator", Voices.idAt(0))
        assertEquals("bm_george", Voices.ORATOR_BASE_VOICE)
        assertTrue(Voices.ORATOR_PITCH < 1.0f)
        assertTrue(Voices.ORATOR_SPEED < 1.0f)
        val george = Voices.all.first { it.id == "bm_george" }
        assertEquals("Male", george.gender)
    }
    @Test fun pitchShiftDeepens() {
        val samples = FloatArray(24000) { 0.5f }
        val shifted = CiceroEngine.pitchShift(samples, 0.8f)
        assertEquals(30000, shifted.size)
        assertTrue(shifted.all { it == 0.5f })
    }
    @Test fun proGateFreeLimit() {
        assertNull(ProGate.blockReason(0, false))
        assertNotNull(ProGate.blockReason(20, false))
        assertNull(ProGate.blockReason(999, true))
    }
    @Test fun proGateRejectsBadCodes() {
        assertNull(ProGate.unlockUntil("CC202612-AAAA-AAAA-AAAA", "202612"))
        assertNull(ProGate.unlockUntil("nonsense", "202612"))
        assertFalse(ProGate.isPro("202611", "202612"))
        assertTrue(ProGate.isPro("202612", "202612"))
    }
}
