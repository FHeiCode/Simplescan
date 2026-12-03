package de.simplescan.app.data

/** Ein Zeichen, wie die Texterkennung es liefert, mit ihrer Sicherheit (0 bis 1). */
data class OcrSymbol(val text: String, val confidence: Float)

/** Ein Wort mit Sicherheit; [symbols] kann leer sein (dann gibt es keine Werte je Zeichen). */
data class OcrWord(val text: String, val confidence: Float, val symbols: List<OcrSymbol> = emptyList())

/** Eine gelesene Zeile mit Schrifthöhe in Pixeln. */
data class OcrLine(val words: List<OcrWord>, val height: Int)

/**
 * Räumt das Ergebnis der Texterkennung auf, bevor es den Feldern zugeordnet wird (ohne Android, per Test prüfbar).
 * Bild-Logos, Linien und Flecken liest die Erkennung gern als Zeichen („&8“, „Oj“) – mit niedriger Sicherheit:
 * - unsichere Zeichen am Anfang oder Ende eines Wortes fallen weg („OjCREATIONS“ → „CREATIONS“),
 * - unsichere kurze Wörter oder Wörter fast ohne Buchstaben fallen ganz weg,
 * - längere unsichere Wörter bleiben (lieber ein Tippfehler im Formular als ein fehlender Name).
 */
object OcrCleanup {
    const val MIN_WORD = 0.5f
    const val MIN_SYMBOL = 0.5f

    data class Result(val lines: List<CardLine>, val report: String)

    fun clean(lines: List<OcrLine>): Result {
        val out = ArrayList<CardLine>()
        val report = StringBuilder()
        for (line in lines) {
            val kept = ArrayList<String>()
            val parts = ArrayList<String>()
            for (w in line.words) {
                val letters = w.text.count { it.isLetter() }
                if (w.confidence < MIN_WORD && (w.text.length <= 3 || letters * 2 < w.text.length)) {
                    parts += "[${w.text} ${fmt(w.confidence)}]"
                    continue
                }
                val (head, core, tail) = trim(w)
                kept += core
                parts += (if (head.isNotEmpty()) "[$head]" else "") + core + (if (tail.isNotEmpty()) "[$tail]" else "") +
                    " " + fmt(w.confidence)
            }
            report.append(parts.joinToString("  ")).append('\n')
            val text = kept.joinToString(" ").trim()
            if (text.isNotEmpty()) out += CardLine(text, line.height)
        }
        return Result(out, report.toString().trimEnd())
    }

    /** Unsichere Zeichen vorn und hinten abtrennen; mindestens zwei Zeichen bleiben übrig. */
    private fun trim(w: OcrWord): Triple<String, String, String> {
        val s = w.symbols
        if (s.size < 3 || s.joinToString("") { it.text } != w.text) return Triple("", w.text, "")
        var a = 0
        var b = s.size
        while (b - a > 2 && s[a].confidence < MIN_SYMBOL) a++
        while (b - a > 2 && s[b - 1].confidence < MIN_SYMBOL) b--
        fun join(from: Int, to: Int) = s.subList(from, to).joinToString("") { it.text }
        return Triple(join(0, a), join(a, b), join(b, s.size))
    }

    private fun fmt(c: Float) = String.format(java.util.Locale.ROOT, "%.2f", c)
}
