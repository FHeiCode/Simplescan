package de.simplescan.app.data

/** Eine erkannte Textzeile der Visitenkarte mit ihrer Schrifthöhe (Pixel), in Lesereihenfolge. */
data class CardLine(val text: String, val height: Int = 0)

/** Kontaktdaten einer Visitenkarte. Alle Felder können leer sein. */
data class ContactCard(
    val name: String = "",
    val company: String = "",
    val title: String = "",
    val phone: String = "",
    val mobile: String = "",
    val email: String = "",
    val website: String = "",
    val address: String = "",
)

/**
 * Ordnet erkannte Textzeilen einer Visitenkarte den Kontaktfeldern zu (ohne Android, darum per Unit-Test prüfbar).
 * Erst das Eindeutige (E-Mail, Webseite, Telefon, Fax wird übergangen), dann Adresse, Firma, Position;
 * der Name ist die übrig gebliebene Zeile, die am besten zu einem Namen passt (passt zur E-Mail, große Schrift,
 * zwei bis vier Wörter ohne Ziffern).
 */
object CardParser {

    private val emailRe = Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}""")
    private val webRe = Regex("""(?i)\b((?:https?://)?(?:www\.)?[a-z0-9\-]+(?:\.[a-z0-9\-]+)*\.[a-z]{2,}(?:/\S*)?)""")
    private val phoneRe = Regex("""\+?\(?\d[\d\s()/.\-]{5,}\d""")
    private val faxWords = Regex("""(?i)\bfax\b|telefax""")
    private val mobileWords = Regex("""(?i)\b(mobil\w*|mobile|handy|cell\w*|mob)\b|^\s*m\s*[:.]""")
    private val labelRe = Regex("""(?i)^\s*(tel(efon)?|phone|fon|mobil\w*|mobile|handy|cell\w*|mob|m|t|p|f|fax|e-?mail|mail|web|www|internet|adresse|address)\s*[.:)]+\s*""")
    private val companyWords = Regex(
        """(?i)\b(gmbh|ag|kg|ohg|ug|e\.?\s?v\.?|mbh|ltd\.?|limited|inc\.?|llc|corp\.?|co\.|company|group|gruppe|s\.?a\.?|s\.?r\.?l\.?|b\.?v\.?|plc|holding)\b"""
    )
    private val titleWords = Regex(
        """(?i)\b(ceo|cto|cfo|coo|founder|gründer\w*|inhaber\w*|geschäftsführ\w*|vorstand|direktor\w*|director|manager\w*|leiter\w*|head|chef\w*|president|vice|vp|partner\w*|berater\w*|consultant|engineer\w*|ingenieur\w*|entwickler\w*|developer|sales|vertrieb\w*|marketing|assistent\w*|assistant|referent\w*|sachbearbeiter\w*|architekt\w*|designer\w*|dr\.|prof\.|rechtsanwalt\w*|steuerberater\w*|officer|specialist|spezialist\w*|technician|techniker\w*|owner|representative)\b"""
    )
    private val streetWords = Regex(
        """(?i)(str\.|straße|strasse|weg\b|allee\b|platz\b|gasse\b|ring\b|damm\b|ufer\b|street|st\.|road|rd\.|avenue|ave\.|lane|boulevard|blvd|building|floor|suite|room|district|area\b|park\b|postfach|p\.?o\.? box|\bno\.)"""
    )
    private val postcodeRe = Regex("""(?i)(\b[A-Z]{0,2}-?\d{4,6}\b\s+\p{L}{2,})|(\p{L}{2,},?\s+\d{4,6}\b)""")

    fun parse(lines: List<CardLine>): ContactCard {
        val rest = lines.map { it.copy(text = it.text.trim()) }.filter { it.text.isNotEmpty() }.toMutableList()
        val used = mutableSetOf<Int>()

        // E-Mail
        var email = ""
        rest.forEachIndexed { i, l ->
            if (email.isEmpty()) emailRe.find(l.text)?.let { email = it.value; used += i }
        }
        // Webseite (keine E-Mail-Domain allein)
        var website = ""
        rest.forEachIndexed { i, l ->
            if (website.isNotEmpty()) return@forEachIndexed
            val t = l.text.replace(emailRe, " ")
            val m = webRe.findAll(t).map { it.value }.firstOrNull { w ->
                w.contains("www.", true) || w.startsWith("http", true) || (w.count { it == '.' } >= 1 && !t.contains('@') && looksLikeDomainLine(t))
            }
            if (m != null) { website = m.trimEnd('.', ',', ';'); used += i }
        }
        // Telefonnummern
        var phone = ""
        var mobile = ""
        rest.forEachIndexed { i, l ->
            if (i in used && emailRe.containsMatchIn(l.text)) return@forEachIndexed
            val numbers = phoneRe.findAll(l.text).map { it.value.trim() }.filter { digits(it) >= 7 }.toList()
            if (numbers.isEmpty()) return@forEachIndexed
            if (postcodeRe.containsMatchIn(l.text) && digits(l.text) < 9) return@forEachIndexed // eher Adresse
            used += i
            if (faxWords.containsMatchIn(l.text) && !mobileWords.containsMatchIn(l.text)) return@forEachIndexed
            val isMobile = mobileWords.containsMatchIn(l.text) || numbers.any { looksMobile(it) }
            val n = cleanPhone(numbers.first())
            if (isMobile && mobile.isEmpty()) mobile = n
            else if (!isMobile && phone.isEmpty()) phone = n
            else if (mobile.isEmpty()) mobile = n
            else if (phone.isEmpty()) phone = n
        }
        // Adresse: Zeilen mit Straße/Postleitzahl, dazu direkt anschließende Zeilen
        val addrIdx = rest.indices.filter { it !in used && (streetWords.containsMatchIn(rest[it].text) || postcodeRe.containsMatchIn(rest[it].text)) }
        val addressLines = mutableListOf<Int>()
        if (addrIdx.isNotEmpty()) {
            val first = addrIdx.first(); val last = addrIdx.last()
            for (i in first..last) if (i !in used && last - first <= 4) addressLines += i
            if (addressLines.isEmpty()) addressLines += addrIdx
            // eine Zeile danach mitnehmen, wenn sie wie ein Land/Ort aussieht (kurz, ohne Ziffern)
            val next = last + 1
            if (next < rest.size && next !in used && rest[next].text.length <= 25 && digits(rest[next].text) == 0 &&
                rest[next].text.split(' ').size <= 3 && !companyWords.containsMatchIn(rest[next].text) &&
                !titleWords.containsMatchIn(rest[next].text) && isCountryOrCity(rest[next].text)
            ) addressLines += next
        }
        used += addressLines
        // Setzt die Karte selbst Kommas ans Zeilenende, sind die übrigen Umbrüche nur Zeilenumbruch → Leerzeichen.
        val addrTexts = addressLines.sorted().map { stripLabel(rest[it].text) }
        val ownCommas = addrTexts.dropLast(1).any { it.endsWith(",") }
        val address = if (ownCommas) addrTexts.joinToString(" ").replace(Regex("\\s+"), " ")
        else addrTexts.joinToString(", ") { it.trimEnd(',') }

        // Firma: Rechtsform-Wort, sonst passend zur Domain
        val domainWord = (website.ifEmpty { email.substringAfter('@', "") })
            .lowercase().removePrefix("http://").removePrefix("https://").removePrefix("www.").substringBefore('.')
        var company = ""
        rest.indices.firstOrNull { it !in used && companyWords.containsMatchIn(rest[it].text) }?.let { company = rest[it].text; used += it }
        if (company.isEmpty() && domainWord.length >= 3) {
            rest.indices.firstOrNull { it !in used && matchesDomain(rest[it].text, domainWord) }?.let { i ->
                company = fixCase(rest[i].text); used += i
                // Logo auf zwei Zeilen („Example“ / „Creations“). Erst über die Domain: „examplecr“ = „example“ + „cr…“.
                // Das Logo-Bild neben der Schrift liest die Texterkennung oft als Zeichen davor („&8 CREATIONS“, „OjCREATIONS“),
                // den ersten Buchstaben in Kapitälchen manchmal falsch („GREATIONS“) oder gar nicht („(REATIONS“).
                fun similarHeight(k: Int, tol: Double) =
                    rest[i].height > 0 && kotlin.math.abs(rest[k].height - rest[i].height) <= tol * rest[i].height
                fun logoText(k: Int): String? {
                    if (k in used) return null
                    val t = rest[k].text.trim().dropWhile { !it.isLetter() }.trim()
                    return t.takeIf { it.isNotEmpty() && digits(it) == 0 && it.split(Regex("\\s+")).size <= 2 }
                }
                val rod = domainWord.removePrefix(rest[i].text.lowercase().filter { it.isLetter() })
                var second: String? = null
                if (rod.length in 2 until domainWord.length) for (k in rest.indices) {
                    var t = logoText(k) ?: continue
                    // Logo-Bild als Buchstaben gelesen („OjCREATIONS“): kurzen Vorspann vor „cr…“ abschneiden
                    val p = t.lowercase().indexOf(rod)
                    if (p in 1..3 && t[p].isLetter()) t = t.substring(p).trim()
                    val w = t.lowercase().filter { it.isLetter() }
                    second = when {
                        w.startsWith(rod) -> t
                        !similarHeight(k, 0.5) || w.length < 5 -> null
                        w.drop(1).startsWith(rod.drop(1)) -> rod[0].uppercase() + t.drop(1) // erster Buchstabe falsch
                        w.startsWith(rod.drop(1)) -> rod[0].uppercase() + t                 // erster Buchstabe fehlt
                        else -> null
                    }
                    if (second != null) { used += k; break }
                }
                // sonst: direkt folgende, etwa gleich große Zeile
                val n = i + 1
                if (second == null && n < rest.size && similarHeight(n, 0.25)) {
                    second = logoText(n)?.let { fixCase(it) }
                    if (second != null) used += n
                } else if (second != null) second = fixCase(second, titleCaps = true)
                second?.let { company += " " + it }
            }
        }
        // Position
        var title = ""
        rest.indices.firstOrNull { it !in used && titleWords.containsMatchIn(rest[it].text) && digits(rest[it].text) == 0 }
            ?.let { title = rest[it].text; used += it }

        // Name: übrige Zeile, die am besten passt
        val local = email.substringBefore('@', "").lowercase()
        val maxH = rest.maxOfOrNull { it.height } ?: 0
        val name = rest.indices.filter { it !in used }
            .map { i -> i to nameScore(rest[i], local, maxH) }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }?.let { rest[it.first].text } ?: ""
        // Das „@“ liest die Texterkennung gern als „a@“ („maxa@…“). Ist der Teil vor dem „a“ genau
        // der Vor-/Nachname (oder beide), war das „a“ zu viel.
        val nameParts = name.lowercase().split(Regex("\\s+")).map { w -> w.filter { it.isLetter() } }.filter { it.length >= 3 }
        if (local.length > 3 && local.endsWith("a") && local.dropLast(1).let { l ->
                l in nameParts || l == nameParts.joinToString("") || l == nameParts.reversed().joinToString("") ||
                    l == nameParts.joinToString(".") || l == nameParts.reversed().joinToString(".")
            }) email = local.dropLast(1) + email.substring(email.indexOf('@'))
        return ContactCard(
            name = name, company = company, title = title, phone = phone, mobile = mobile,
            email = email, website = website, address = address,
        )
    }

    /** Wie sehr sieht eine Zeile nach einem Personennamen aus? 0 = gar nicht. */
    private fun nameScore(l: CardLine, emailLocal: String, maxHeight: Int): Double {
        val t = l.text
        if (digits(t) > 0 || t.contains('@') || t.length > 40) return 0.0
        val words = t.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.size !in 2..4) return 0.0
        if (!words.all { it.first().isUpperCase() || it.lowercase() in setOf("von", "van", "de", "der", "zu", "di", "da") }) return 0.0
        var s = 1.0
        if (emailLocal.isNotEmpty() && words.any { w -> w.length >= 3 && emailLocal.contains(w.lowercase().filter { it.isLetter() }) }) s += 3.0
        if (maxHeight > 0) s += 1.5 * l.height / maxHeight
        if (words.size == 2) s += 0.5
        return s
    }

    /**
     * Logos in Kapitälchen liest die Texterkennung mit wildem Wechsel aus Groß/Klein („ExamplE“, „CReATIONS“).
     * Solche Wörter werden „Example“, „Creations“. Normale Schreibweisen („McDonald“, „IBM“) bleiben.
     * titleCaps: auch reine Großschrift umwandeln (zweite Logozeile, sicher über die Domain gefunden).
     */
    fun fixCase(t: String, titleCaps: Boolean = false): String = t.split(' ').joinToString(" ") { w ->
        if (companyWords.matches(w)) return@joinToString w // „GmbH“, „KG“ bleiben
        val letters = w.filter { it.isLetter() }
        val switches = letters.zipWithNext().count { (a, b) -> a.isLowerCase() && b.isUpperCase() }
        val oddEnd = letters.length >= 3 && letters.last().isUpperCase() && letters[letters.length - 2].isLowerCase()
        val allCaps = letters.length >= 4 && letters.all { it.isUpperCase() }
        if (switches >= 2 || oddEnd || (letters.length >= 3 && letters.drop(1).count { it.isUpperCase() } >= 2 && letters.any { it.isLowerCase() }) || (titleCaps && allCaps))
            w.lowercase().replaceFirstChar { it.uppercase() }
        else w
    }

    private fun looksLikeDomainLine(t: String): Boolean = t.trim().split(Regex("\\s+")).size <= 2

    private fun matchesDomain(text: String, domainWord: String): Boolean {
        val letters = text.lowercase().filter { it.isLetter() }
        if (letters.length < 3 || digits(text) > 0) return false
        val prefix = domainWord.take(minOf(6, domainWord.length))
        return letters.startsWith(prefix) || letters.contains(domainWord) || domainWord.contains(letters.take(6))
    }

    private val countries = setOf(
        "deutschland", "germany", "österreich", "austria", "schweiz", "switzerland", "china", "usa", "france",
        "frankreich", "italy", "italien", "spain", "spanien", "netherlands", "niederlande", "uk", "united kingdom",
        "japan", "korea", "singapore", "hong kong", "taiwan", "belgium", "belgien", "poland", "polen",
    )

    private fun isCountryOrCity(t: String): Boolean = t.trim().trimEnd('.', ',').lowercase() in countries

    private fun digits(s: String) = s.count { it.isDigit() }

    /** Mobilnummer an der Vorwahl erkennen (deutsche 015x/016x/017x, +49 15x…, chinesische 1[3-9]x mit 11 Stellen). */
    private fun looksMobile(n: String): Boolean {
        val d = n.filter { it.isDigit() }
        return Regex("^(0049|49)?0?1[5-7]\\d").containsMatchIn(d) && d.length >= 10 ||
            Regex("^(0086|86)?1[3-9]\\d{9}$").matches(d)
    }

    private fun stripLabel(t: String) = t.replace(labelRe, "").trim()

    /** Nummer aufräumen: Beschriftung weg, nur Ziffern, +, Leerzeichen, Klammern, Bindestriche, Schrägstriche. */
    fun cleanPhone(n: String): String =
        stripLabel(n).filter { it.isDigit() || it in "+ ()-/" }.replace(Regex("\\s+"), " ").trim()
            // Ländervorwahl in Klammern „(86)1380…“ oder „(0086)“ → „+86 1380…“ (wählbar); „(030)“ bleibt Ortsvorwahl
            .replace(Regex("^\\((?:00)?([1-9]\\d{0,2})\\)\\s*"), "+$1 ")
            .replace(Regex("^00([1-9])"), "+$1")

    /** vCard 3.0 für Kontakte-Apps und zum Teilen. */
    fun toVCard(c: ContactCard): String {
        fun esc(s: String) = s.replace("\\", "\\\\").replace(",", "\\,").replace(";", "\\;").replace("\n", "\\n")
        val parts = c.name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val last = parts.lastOrNull().orEmpty()
        val first = parts.dropLast(1).joinToString(" ")
        return buildList {
            add("BEGIN:VCARD")
            add("VERSION:3.0")
            add("N:${esc(last)};${esc(first)};;;")
            add("FN:${esc(c.name.ifBlank { c.company })}")
            if (c.company.isNotBlank()) add("ORG:${esc(c.company)}")
            if (c.title.isNotBlank()) add("TITLE:${esc(c.title)}")
            if (c.phone.isNotBlank()) add("TEL;TYPE=WORK,VOICE:${c.phone}")
            if (c.mobile.isNotBlank()) add("TEL;TYPE=CELL:${c.mobile}")
            if (c.email.isNotBlank()) add("EMAIL;TYPE=INTERNET,WORK:${c.email}")
            if (c.website.isNotBlank()) add("URL:${c.website}")
            if (c.address.isNotBlank()) add("ADR;TYPE=WORK:;;${esc(c.address)};;;;")
            add("END:VCARD")
        }.joinToString("\r\n", postfix = "\r\n")
    }
}
