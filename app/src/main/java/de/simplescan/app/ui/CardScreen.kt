package de.simplescan.app.ui

import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.provider.ContactsContract
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import de.simplescan.app.data.CardOcr
import de.simplescan.app.data.CardParser
import de.simplescan.app.data.ContactCard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private val Green = Color(0xFF1F6F5C)
private val Mint = Color(0xFFB9E4D6)

/**
 * Visitenkarte: Bild oben, darunter die erkannten Kontaktdaten zum Prüfen und Korrigieren.
 * „Als Kontakt speichern“ öffnet die Kontakte-App vorausgefüllt (keine Kontakte-Berechtigung nötig),
 * „vCard teilen“ gibt eine .vcf-Datei weiter, „Als PDF speichern“ geht in den gewohnten Speichern-Dialog.
 */
@Composable
fun CardScreen(file: File, vm: ScanViewModel, onSavePdf: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    BackHandler { onClose() }
    var image by remember { mutableStateOf<ImageBitmap?>(null) }
    var reading by rememberSaveable { mutableStateOf(true) }
    var name by rememberSaveable { mutableStateOf("") }
    var company by rememberSaveable { mutableStateOf("") }
    var title by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var mobile by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var website by rememberSaveable { mutableStateOf("") }
    var address by rememberSaveable { mutableStateOf("") }
    var ocrDone by rememberSaveable { mutableStateOf(false) }
    var rawText by rememberSaveable { mutableStateOf("") } // was die Texterkennung gelesen hat, Zeile für Zeile
    var showRaw by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(file) {
        val bmp = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(file.absolutePath) }
        if (bmp == null) { reading = false; return@LaunchedEffect }
        image = bmp.asImageBitmap()
        if (ocrDone) return@LaunchedEffect
        try {
            val result = CardOcr.recognize(bmp)
            rawText = result.report
            val c = CardParser.parse(result.lines)
            name = c.name; company = c.company; title = c.title; phone = c.phone; mobile = c.mobile
            email = c.email; website = c.website; address = c.address
            if (listOf(name, company, phone, mobile, email, website, address).all { it.isBlank() }) {
                vm.show("Auf der Karte wurde kein Text erkannt. Du kannst die Felder selbst ausfüllen.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            vm.show("Texterkennung fehlgeschlagen: ${e.message ?: e.javaClass.simpleName}")
        }
        // Nicht bei Abbruch (z. B. Neuaufbau beim Zurückdrehen nach dem Quer-Scan): dann neu lesen.
        ocrDone = true
        reading = false
    }

    fun card() = ContactCard(
        name.trim(), company.trim(), title.trim(), phone.trim(), mobile.trim(), email.trim(), website.trim(), address.trim(),
    )

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().background(Green).windowInsetsPadding(WindowInsets.statusBars).padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, "Schließen", tint = Color.White) }
            Text("Visitenkarte", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            image?.let {
                Image(
                    it, "Visitenkarte", contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp).clip(RoundedCornerShape(12.dp)),
                )
            }
            if (reading) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Green)
                    Spacer(Modifier.width(8.dp))
                    Text("Text wird gelesen …")
                }
            } else {
                Text(
                    "Bitte prüfen und bei Bedarf korrigieren:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Field("Name", name) { name = it }
            Field("Firma", company) { company = it }
            Field("Position", title) { title = it }
            Field("Telefon", phone, KeyboardType.Phone) { phone = it }
            Field("Mobil", mobile, KeyboardType.Phone) { mobile = it }
            Field("E-Mail", email, KeyboardType.Email) { email = it }
            Field("Webseite", website, KeyboardType.Uri) { website = it }
            Field("Adresse", address, singleLine = false) { address = it }
            // Gelesener Text zum Nachsehen und Kopieren (falls ein Feld falsch zugeordnet wurde)
            if (rawText.isNotBlank()) {
                TextButton(onClick = { showRaw = !showRaw }) {
                    Text(if (showRaw) "Gelesenen Text ausblenden" else "Gelesenen Text zeigen")
                }
                if (showRaw) Text(
                    "Zahl = Sicherheit der Texterkennung (0 bis 1). In [eckigen Klammern]: als unsicher weggelassen.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (showRaw) SelectionContainer {
                    Text(
                        rawText, style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp)).padding(12.dp),
                    )
                }
            }
        }
        Column(
            Modifier.fillMaxWidth()
                .background(Green, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = { saveContact(context, card(), vm) },
                enabled = !reading, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Green),
            ) { Icon(Icons.Outlined.PersonAdd, null); Text("  Als Kontakt speichern") }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { shareVCard(context, card(), vm) }, enabled = !reading, modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                ) { Icon(Icons.Outlined.Share, null); Text("  vCard teilen") }
                OutlinedButton(
                    onClick = onSavePdf, enabled = !reading, modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                ) { Icon(Icons.Outlined.PictureAsPdf, null); Text("  Als PDF") }
            }
        }
    }
}

@Composable
private fun Field(
    label: String, value: String, type: KeyboardType = KeyboardType.Text, singleLine: Boolean = true,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) },
        singleLine = singleLine, minLines = if (singleLine) 1 else 2,
        keyboardOptions = KeyboardOptions(keyboardType = type),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Kontakte-App öffnen, alle Felder vorausgefüllt. Braucht keine Berechtigung, gespeichert wird dort. */
private fun saveContact(context: Context, c: ContactCard, vm: ScanViewModel) {
    val i = Intent(ContactsContract.Intents.Insert.ACTION).apply {
        type = ContactsContract.RawContacts.CONTENT_TYPE
        if (c.name.isNotBlank()) putExtra(ContactsContract.Intents.Insert.NAME, c.name)
        if (c.company.isNotBlank()) putExtra(ContactsContract.Intents.Insert.COMPANY, c.company)
        if (c.title.isNotBlank()) putExtra(ContactsContract.Intents.Insert.JOB_TITLE, c.title)
        val first = c.phone.ifBlank { c.mobile }
        val firstIsMobile = c.phone.isBlank()
        if (first.isNotBlank()) {
            putExtra(ContactsContract.Intents.Insert.PHONE, first)
            putExtra(
                ContactsContract.Intents.Insert.PHONE_TYPE,
                if (firstIsMobile) ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE else ContactsContract.CommonDataKinds.Phone.TYPE_WORK,
            )
        }
        if (!firstIsMobile && c.mobile.isNotBlank()) {
            putExtra(ContactsContract.Intents.Insert.SECONDARY_PHONE, c.mobile)
            putExtra(ContactsContract.Intents.Insert.SECONDARY_PHONE_TYPE, ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE)
        }
        if (c.email.isNotBlank()) {
            putExtra(ContactsContract.Intents.Insert.EMAIL, c.email)
            putExtra(ContactsContract.Intents.Insert.EMAIL_TYPE, ContactsContract.CommonDataKinds.Email.TYPE_WORK)
        }
        if (c.address.isNotBlank()) {
            putExtra(ContactsContract.Intents.Insert.POSTAL, c.address)
            putExtra(ContactsContract.Intents.Insert.POSTAL_TYPE, ContactsContract.CommonDataKinds.StructuredPostal.TYPE_WORK)
        }
        if (c.website.isNotBlank()) {
            val web = ContentValues().apply {
                put(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE)
                put(ContactsContract.CommonDataKinds.Website.URL, c.website)
                put(ContactsContract.CommonDataKinds.Website.TYPE, ContactsContract.CommonDataKinds.Website.TYPE_WORK)
            }
            putParcelableArrayListExtra(ContactsContract.Intents.Insert.DATA, arrayListOf(web))
        }
    }
    try {
        context.startActivity(i)
    } catch (e: ActivityNotFoundException) {
        vm.show("Keine Kontakte-App gefunden. Teile die Karte stattdessen als vCard.")
    }
}

/** vCard-Datei erzeugen und über das Teilen-Menü weitergeben. */
private fun shareVCard(context: Context, c: ContactCard, vm: ScanViewModel) {
    try {
        val dir = File(context.cacheDir, "vcard").apply { mkdirs() }
        val base = c.name.ifBlank { c.company }.ifBlank { "Kontakt" }
            .replace(Regex("[\\\\/:*?\"<>|]"), "_").take(60)
        val f = File(dir, "$base.vcf")
        f.writeText(CardParser.toVCard(c), Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", f)
        val send = Intent(Intent.ACTION_SEND).setType("text/x-vcard")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, base)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, "vCard teilen"))
    } catch (e: Exception) {
        vm.show("vCard konnte nicht geteilt werden: ${e.message ?: e.javaClass.simpleName}")
    }
}
