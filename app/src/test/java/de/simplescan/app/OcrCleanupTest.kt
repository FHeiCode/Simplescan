package de.simplescan.app

import de.simplescan.app.data.OcrCleanup
import de.simplescan.app.data.OcrLine
import de.simplescan.app.data.OcrSymbol
import de.simplescan.app.data.OcrWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrCleanupTest {
    /** Wort aus Zeichen; Großbuchstaben-Präfix [weak] Zeichen bekommen niedrige Sicherheit. */
    private fun word(text: String, conf: Float, weakHead: Int = 0, weakTail: Int = 0) = OcrWord(
        text, conf,
        text.mapIndexed { i, c -> OcrSymbol(c.toString(), if (i < weakHead || i >= text.length - weakTail) 0.2f else 0.95f) },
    )

    @Test
    fun logoJunkIsRemoved() {
        val r = OcrCleanup.clean(
            listOf(
                OcrLine(listOf(word("Example", 0.9f)), 60),
                OcrLine(listOf(word("OjCREATIONS", 0.62f, weakHead = 2)), 40),
                OcrLine(listOf(word("&8", 0.21f), word("Design", 0.93f)), 40),
            )
        )
        assertEquals(listOf("Example", "CREATIONS", "Design"), r.lines.map { it.text })
        assertTrue(r.report, r.report.contains("[Oj]CREATIONS"))
        assertTrue(r.report, r.report.contains("[&8 0.21]"))
    }

    @Test
    fun uncertainLongWordsStay() {
        // Ein unsicherer, aber echter Name soll nicht verschwinden
        val r = OcrCleanup.clean(listOf(OcrLine(listOf(word("Bxample", 0.4f), word("Wang", 0.45f)), 40)))
        assertEquals("Bxample Wang", r.lines.single().text)
    }

    @Test
    fun withoutSymbolsNothingIsTrimmed() {
        val r = OcrCleanup.clean(listOf(OcrLine(listOf(OcrWord("max@example.com", 0.3f)), 26)))
        assertEquals("max@example.com", r.lines.single().text)
    }
}
