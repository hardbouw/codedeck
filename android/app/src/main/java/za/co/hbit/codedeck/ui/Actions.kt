package za.co.hbit.codedeck.ui

import android.app.SearchManager
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.wifi.WifiNetworkSuggestion
import android.os.Build
import android.os.PersistableBundle
import android.provider.ContactsContract
import android.provider.Settings
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.core.content.FileProvider
import za.co.hbit.codedeck.R
import za.co.hbit.codedeck.parse.Content
import za.co.hbit.codedeck.parse.WifiSecurity
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Everything that leaves the app. Each call is guarded: no app to take it means a message. */
class AppActions(
    private val context: Context,
    private val scope: CoroutineScope,
    private val addWifi: (Intent) -> Unit,
    private val createCsv: (String) -> Unit,
    private val askToSavePictures: () -> Unit,
) {
    fun toast(message: Int) = Toast.makeText(context, context.getString(message), Toast.LENGTH_SHORT).show()

    private fun tryStart(intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (_: Exception) {
        // No handler, or the system refused this link.
        false
    }

    private fun start(intent: Intent) {
        if (!tryStart(intent)) toast(R.string.no_app)
    }

    fun openUrl(url: String) = start(Intent(Intent.ACTION_VIEW, Uri.parse(url).normalizeScheme()))

    fun openWith(uri: String) {
        val view = Intent(Intent.ACTION_VIEW, Uri.parse(uri).normalizeScheme())
        start(Intent.createChooser(view, context.getString(R.string.open_with)))
    }

    fun copy(text: String, sensitive: Boolean = false) {
        val clip = ClipData.newPlainText("CodeDeck", text)
        if (sensitive) {
            // Keeps the password out of the clipboard preview and history.
            val key = if (Build.VERSION.SDK_INT >= 33) ClipDescription.EXTRA_IS_SENSITIVE else "android.content.extra.IS_SENSITIVE"
            clip.description.extras = PersistableBundle().apply { putBoolean(key, true) }
        }
        try {
            context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
            toast(R.string.copied)
        } catch (_: Exception) {
            toast(R.string.save_failed)
        }
    }

    fun share(text: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        start(Intent.createChooser(send, null))
    }

    fun webSearch(query: String) {
        val search = Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, query)
        if (!tryStart(search)) openUrl("https://www.google.com/search?q=" + Uri.encode(query))
    }

    fun dial(number: String) = start(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)))

    fun sms(sms: Content.Sms) = start(
        Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(sms.number, "+,;")))
            .putExtra("sms_body", sms.body),
    )

    fun email(email: Content.Email) {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + Uri.encode(email.to, "@,+")))
            .putExtra(Intent.EXTRA_EMAIL, email.to.split(',').map { it.trim() }.toTypedArray())
            .putExtra(Intent.EXTRA_SUBJECT, email.subject)
            .putExtra(Intent.EXTRA_TEXT, email.body)
        start(intent)
    }

    fun map(geo: Content.Geo) = start(Intent(Intent.ACTION_VIEW, Uri.parse(geo.uri)))

    /** Hands the details to the phone's own contact form, so no contacts permission is needed. */
    fun addContact(contact: Content.Contact) {
        val intent = Intent(Intent.ACTION_INSERT).setType(ContactsContract.RawContacts.CONTENT_TYPE)
        intent.putExtra(ContactsContract.Intents.Insert.NAME, contact.name)
        intent.putExtra(ContactsContract.Intents.Insert.COMPANY, contact.organisation)
        intent.putExtra(ContactsContract.Intents.Insert.JOB_TITLE, contact.title)
        intent.putExtra(ContactsContract.Intents.Insert.NOTES, contact.note)
        intent.putExtra(ContactsContract.Intents.Insert.POSTAL, contact.addresses.firstOrNull())
        val phones = listOf(
            ContactsContract.Intents.Insert.PHONE,
            ContactsContract.Intents.Insert.SECONDARY_PHONE,
            ContactsContract.Intents.Insert.TERTIARY_PHONE,
        )
        contact.phones.zip(phones).forEach { (value, key) -> intent.putExtra(key, value) }
        val emails = listOf(
            ContactsContract.Intents.Insert.EMAIL,
            ContactsContract.Intents.Insert.SECONDARY_EMAIL,
            ContactsContract.Intents.Insert.TERTIARY_EMAIL,
        )
        contact.emails.zip(emails).forEach { (value, key) -> intent.putExtra(key, value) }
        val websites = ArrayList(
            contact.urls.map {
                ContentValues().apply {
                    put(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE)
                    put(ContactsContract.CommonDataKinds.Website.URL, it)
                }
            },
        )
        if (websites.isNotEmpty()) intent.putParcelableArrayListExtra(ContactsContract.Intents.Insert.DATA, websites)
        start(intent)
    }

    /** Android 11+ can show its own "save this network" prompt, except for WEP and enterprise. */
    fun canConnect(wifi: Content.Wifi): Boolean = Build.VERSION.SDK_INT >= 30 &&
        (wifi.security == WifiSecurity.OPEN || wifi.security == WifiSecurity.WPA || wifi.security == WifiSecurity.SAE)

    @RequiresApi(30)
    fun connect(wifi: Content.Wifi) {
        try {
            val builder = WifiNetworkSuggestion.Builder().setSsid(wifi.ssid)
            when (wifi.security) {
                WifiSecurity.WPA -> builder.setWpa2Passphrase(wifi.password)
                WifiSecurity.SAE -> builder.setWpa3Passphrase(wifi.password)
                else -> Unit
            }
            if (wifi.hidden) builder.setIsHiddenSsid(true)
            val intent = Intent(Settings.ACTION_WIFI_ADD_NETWORKS)
                .putParcelableArrayListExtra(Settings.EXTRA_WIFI_NETWORK_LIST, arrayListOf(builder.build()))
            try {
                addWifi(intent)
            } catch (_: Exception) {
                // No "save network" screen on this phone: the user adds it by hand.
                if (wifi.password.isNotEmpty()) copy(wifi.password, sensitive = true)
                wifiSettings()
            }
        } catch (_: Exception) {
            // The builder refuses passwords of the wrong length or with non-ASCII characters.
            toast(R.string.wifi_invalid)
        }
    }

    fun wifiSettings() = start(Intent(Settings.ACTION_WIFI_SETTINGS))

    fun appSettings() = start(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
    )

    fun saveCsv(name: String) {
        try {
            createCsv(name)
        } catch (_: Exception) {
            toast(R.string.no_app)
        }
    }

    private fun shareFile(name: String, type: String, write: (File) -> Unit) {
        scope.launch {
            val uri = withContext(Dispatchers.IO) {
                runCatching {
                    val folder = File(context.cacheDir, "shared").apply { mkdirs() }
                    val file = File(folder, name).also(write)
                    FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                }.getOrNull()
            }
            if (uri == null) {
                toast(R.string.save_failed)
                return@launch
            }
            val send = Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            send.clipData = ClipData.newRawUri(name, uri)
            start(Intent.createChooser(send, null))
        }
    }

    fun shareCsv(name: String, csv: String) = shareFile(name, "text/csv") { it.writeText(csv, Charsets.UTF_8) }

    fun sharePng(name: String, bitmap: Bitmap) = shareFile(name, "image/png") { file ->
        file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    fun requestPictureStorage() = askToSavePictures()
}

val LocalActions = staticCompositionLocalOf<AppActions> { error("No actions") }
