package de.simplescan.app

import de.simplescan.app.data.RemoteLink
import de.simplescan.app.data.ShareText
import org.junit.Assert.assertEquals
import org.junit.Test

class ShareTextTest {
    @Test
    fun subjects() {
        assertEquals("a.pdf", ShareText.subject(listOf("a.pdf")))
        assertEquals("3 Scans", ShareText.subject(listOf("a", "b", "c")))
    }

    @Test
    fun singleAttachment() {
        assertEquals("Anbei der Scan „a.pdf“.", ShareText.body(listOf("a.pdf"), emptyList()))
    }

    @Test
    fun singleLink() {
        assertEquals(
            "Hier ist der Scan „b.pdf“:\nhttps://c.de/s/X",
            ShareText.body(emptyList(), listOf(RemoteLink("b.pdf", "https://c.de/s/X", false))),
        )
    }

    @Test
    fun mixedWithLoginHint() {
        val body = ShareText.body(
            listOf("a.pdf", "b.pdf"),
            listOf(RemoteLink("c.pdf", "https://dav/c.pdf", true)),
        )
        assertEquals(
            "Anbei 2 Scans:\n- a.pdf\n- b.pdf\n\nLinks:\n- c.pdf: https://dav/c.pdf\n\n(Zum Öffnen der Links sind Zugangsdaten für den Server nötig.)",
            body,
        )
    }
}

class FolderLinkTest {
    private val folder = "https://cloud.example.de/s/AbC123"

    @org.junit.Test
    fun singleScanInSharedFolder() {
        org.junit.Assert.assertEquals(
            "Hier ist der Scan „a.pdf“. Er liegt im freigegebenen Ordner:\n$folder",
            ShareText.body(emptyList(), listOf(RemoteLink("a.pdf", folder, false, folder = true))),
        )
    }

    @org.junit.Test
    fun severalScansShareOneLink() {
        val body = ShareText.body(
            emptyList(),
            listOf(RemoteLink("a.pdf", folder, false, true), RemoteLink("b.pdf", folder, false, true)),
        )
        org.junit.Assert.assertEquals("Im freigegebenen Ordner:\n$folder\n- a.pdf\n- b.pdf", body)
    }

    @org.junit.Test
    fun mixedWithAttachment() {
        val body = ShareText.body(listOf("c.pdf"), listOf(RemoteLink("a.pdf", folder, false, true)))
        org.junit.Assert.assertEquals("Anbei der Scan „c.pdf“.\n\nIm freigegebenen Ordner:\n$folder\n- a.pdf", body)
    }

    @org.junit.Test
    fun shareLinkValidation() {
        org.junit.Assert.assertNull(ShareText.shareLinkProblem(""))
        org.junit.Assert.assertNull(ShareText.shareLinkProblem(" $folder "))
        org.junit.Assert.assertNotNull(ShareText.shareLinkProblem("cloud.example.de/s/x"))
        org.junit.Assert.assertNotNull(ShareText.shareLinkProblem("https://cloud.example.de/s/a b"))
    }
}
