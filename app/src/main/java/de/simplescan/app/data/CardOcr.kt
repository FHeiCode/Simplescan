package de.simplescan.app.data

import android.graphics.Bitmap
import android.graphics.Matrix
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Texterkennung für Visitenkarten mit ML Kit (Modell in der App, läuft ohne Internet und ohne Play-Dienste).
 * Ist die Karte gedreht fotografiert, wird in 90°-Schritten probiert und die Lage mit dem meisten Text genommen.
 */
object CardOcr {

    /** Gelesene Zeilen (aufgeräumt, siehe [OcrCleanup]) und ein Bericht mit der Sicherheit je Wort. */
    suspend fun recognize(bitmap: Bitmap): OcrCleanup.Result {
        val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            var best = OcrCleanup.Result(emptyList(), "")
            var bestScore = -1
            for (deg in intArrayOf(0, 90, 270, 180)) {
                val img = if (deg == 0) bitmap else rotate(bitmap, deg)
                val lines = try { run(client, img) } finally { if (img !== bitmap) img.recycle() }
                val score = lines.lines.sumOf { l -> l.text.count { it.isLetterOrDigit() } }
                if (score > bestScore) { best = lines; bestScore = score }
                if (deg == 0 && score >= 40) break // aufrecht und genug Text: nicht weiter probieren
            }
            return best
        } finally {
            client.close()
        }
    }

    private suspend fun run(client: com.google.mlkit.vision.text.TextRecognizer, bmp: Bitmap): OcrCleanup.Result =
        suspendCancellableCoroutine { cont ->
            client.process(InputImage.fromBitmap(bmp, 0))
                .addOnSuccessListener { text ->
                    val lines = text.textBlocks.flatMap { b -> b.lines }.map { l ->
                        OcrLine(
                            l.elements.map { e ->
                                OcrWord(e.text, e.confidence, e.symbols.map { OcrSymbol(it.text, it.confidence) })
                            },
                            l.boundingBox?.height() ?: 0,
                        )
                    }
                    cont.resume(OcrCleanup.clean(lines))
                }
                .addOnFailureListener { cont.resumeWithException(it) }
        }

    private fun rotate(src: Bitmap, deg: Int): Bitmap {
        val m = Matrix().apply { postRotate(deg.toFloat()) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    }
}
