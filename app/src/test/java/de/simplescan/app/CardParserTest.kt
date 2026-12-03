package de.simplescan.app

import de.simplescan.app.data.CardLine
import de.simplescan.app.data.CardParser
import de.simplescan.app.data.ContactCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CardParserTest {
    private fun lines(vararg l: Pair<String, Int>) = l.map { CardLine(it.first, it.second) }

    @Test
    fun germanCard() {
        val c = CardParser.parse(
            lines(
                "Muster Technik GmbH" to 30,
                "Dr. Anna Beispiel" to 40,
                "Leiterin Vertrieb" to 22,
                "Hauptstraße 12" to 20,
                "80331 München" to 20,
                "Tel.: +49 89 123456-0" to 20,
                "Fax: +49 89 123456-99" to 20,
                "Mobil: 0171 2345678" to 20,
                "anna.beispiel@muster-technik.de" to 20,
                "www.muster-technik.de" to 20,
            )
        )
        assertEquals("Muster Technik GmbH", c.company)
        assertEquals("+49 89 123456-0", c.phone)
        assertEquals("0171 2345678", c.mobile)
        assertEquals("anna.beispiel@muster-technik.de", c.email)
        assertEquals("www.muster-technik.de", c.website)
        assertEquals("Hauptstraße 12, 80331 München", c.address)
        assertEquals("Leiterin Vertrieb", c.title)
        assertEquals("Dr. Anna Beispiel", c.name)
    }

    @Test
    fun englishCardWithDomainCompany() {
        // Aufbau wie die Visitenkarte vom 01.12. (erfundene Daten)
        val c = CardParser.parse(
            lines(
                "Max Example" to 30,
                "Building 1-2-3, Sample Road" to 16,
                "Example Development Area," to 16,
                "Beijing 100000, China" to 16,
                "(Mobile): (86)1380-000-0000" to 16,
                "max@exampleco.com" to 16,
                "www.exampleco.com" to 16,
                "Exampleco" to 40,
                "Creations" to 40,
            )
        )
        assertEquals("Max Example", c.name)
        assertEquals("Exampleco Creations", c.company)
        assertEquals("max@exampleco.com", c.email)
        assertEquals("www.exampleco.com", c.website)
        assertEquals("+86 1380-000-0000", c.mobile)
        assertTrue(c.address, c.address.startsWith("Building 1-2-3, Sample Road"))
        assertTrue(c.address, c.address.contains("Beijing 100000"))
    }

    @Test
    fun mobileRecognizedByPrefix() {
        val c = CardParser.parse(lines("Eva Klein" to 30, "+49 160 1234567" to 15, "040 123456" to 15))
        assertEquals("+49 160 1234567", c.mobile)
        assertEquals("040 123456", c.phone)
        assertEquals("Eva Klein", c.name)
    }

    @Test
    fun emptyInputGivesEmptyCard() {
        assertEquals(ContactCard(), CardParser.parse(emptyList()))
    }

    @Test
    fun vcardEscapesAndSplitsName() {
        val v = CardParser.toVCard(ContactCard(name = "Anna Maria Beispiel", company = "A; B, C", phone = "+49 1", email = "a@b.de"))
        assertTrue(v.contains("N:Beispiel;Anna Maria;;;\r\n"))
        assertTrue(v.contains("FN:Anna Maria Beispiel\r\n"))
        assertTrue(v.contains("ORG:A\\; B\\, C\r\n"))
        assertTrue(v.contains("TEL;TYPE=WORK,VOICE:+49 1\r\n"))
        assertTrue(v.startsWith("BEGIN:VCARD\r\nVERSION:3.0\r\n"))
        assertTrue(v.endsWith("END:VCARD\r\n"))
    }

    @Test
    fun smallCapsLogoAndOcrSlips() {
        // Aufbau wie die Karte vom 03.12. (erfundene Daten): Logo in Kapitälchen, „@“ als „a@“ gelesen
        val c = CardParser.parse(
            lines(
                "Max Example" to 40,
                "Building 1-2-3, Sample Road," to 26,
                "Beijing Economic-Technological" to 26,
                "Development Area," to 26,
                "Beijing 100000, China" to 26,
                "(Mobile): (86)1380-000-0000" to 26,
                "maxa@examplecr.com" to 26,
                "www.examplecr.com" to 26,
                "ExamplE" to 60,
                "CReATIONS" to 40,
            )
        )
        assertEquals("Max Example", c.name)
        assertEquals("Example Creations", c.company)
        assertEquals("max@examplecr.com", c.email)
        assertEquals("+86 1380-000-0000", c.mobile)
        assertEquals("Building 1-2-3, Sample Road, Beijing Economic-Technological Development Area, Beijing 100000, China", c.address)
    }

    @Test
    fun phoneAndCaseCleanup() {
        assertEquals("(030) 1234567", CardParser.cleanPhone("(030) 1234567"))
        assertEquals("+49 171 1234567", CardParser.cleanPhone("0049 171 1234567"))
        assertEquals("IBM GmbH", CardParser.fixCase("IBM GmbH"))
        assertEquals("McDonald", CardParser.fixCase("McDonald"))
    }

    @Test
    fun logoSecondLineWithOcrNoise() {
        // Querformat-Scan: das Logo-Bild vor „Creations“ wird als Zeichen gelesen, erster Buchstabe falsch/fehlt
        for ((second, h) in listOf("&8 CReATIONS" to 40, "GREATIONS" to 42, "(REATIONS" to 38, "»© Creations" to 30, "OjCREATIONS" to 40, "Oj CReATIONS" to 40)) {
            val c = CardParser.parse(
                lines(
                    "Max Example" to 40,
                    "Building 1-2-3, Sample Road," to 26,
                    "Beijing 100000, China" to 26,
                    "(Mobile): (86)1380-000-0000" to 26,
                    "max@examplecr.com" to 26,
                    "www.examplecr.com" to 26,
                    "ExamplE" to 44,
                    second to h,
                )
            )
            assertEquals(second, "Example Creations", c.company)
            assertEquals(second, "Max Example", c.name)
        }
    }
}
