package de.simplescan.app.data

/** Ein hochgeladener Scan mit seinem Link. [folder]: Link zum freigegebenen Ordner statt zur Datei. */
data class RemoteLink(val name: String, val link: String, val needsLogin: Boolean, val folder: Boolean = false)

/** Betreff und Text beim Versenden (ohne Android, darum per Unit-Test prüfbar). */
object ShareText {

    /** Prüft einen eingetragenen Freigabe-Link; Fehlermeldung oder null, wenn in Ordnung (leer ist erlaubt). */
    fun shareLinkProblem(input: String): String? {
        val s = input.trim()
        if (s.isEmpty()) return null
        if (!s.startsWith("https://") && !s.startsWith("http://")) return "Der Freigabe-Link muss mit https:// beginnen."
        if (s.any { it.isWhitespace() }) return "Der Freigabe-Link darf keine Leerzeichen enthalten."
        return null
    }

    fun subject(names: List<String>): String = when (names.size) {
        0 -> "Scan"
        1 -> names[0]
        else -> "${names.size} Scans"
    }

    /** [attached]: Namen der angehängten PDFs, [links]: hochgeladene Scans. */
    fun body(attached: List<String>, links: List<RemoteLink>): String {
        val parts = mutableListOf<String>()
        when (attached.size) {
            0 -> Unit
            1 -> parts += "Anbei der Scan „${attached[0]}“."
            else -> parts += "Anbei ${attached.size} Scans:\n" + attached.joinToString("\n") { "- $it" }
        }
        // Scans in einem freigegebenen Ordner: Link einmal nennen, Dateinamen darunter.
        val inFolder = links.filter { it.folder }.groupBy { it.link }
        val single = links.filterNot { it.folder }
        for ((link, files) in inFolder) {
            parts += if (files.size == 1 && attached.isEmpty() && single.isEmpty() && inFolder.size == 1) {
                "Hier ist der Scan „${files[0].name}“. Er liegt im freigegebenen Ordner:\n$link"
            } else {
                "Im freigegebenen Ordner:\n$link\n" + files.joinToString("\n") { "- ${it.name}" }
            }
        }
        if (single.size == 1 && attached.isEmpty() && inFolder.isEmpty()) {
            parts += "Hier ist der Scan „${single[0].name}“:\n${single[0].link}"
        } else if (single.isNotEmpty()) {
            parts += "Links:\n" + single.joinToString("\n") { "- ${it.name}: ${it.link}" }
        }
        if (links.any { it.needsLogin }) {
            parts += "(Zum Öffnen der Links sind Zugangsdaten für den Server nötig.)"
        }
        return parts.joinToString("\n\n")
    }
}
