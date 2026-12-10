package za.co.hbit.codedeck.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import za.co.hbit.codedeck.R
import za.co.hbit.codedeck.export.Dates
import za.co.hbit.codedeck.parse.Chars
import za.co.hbit.codedeck.parse.Content
import za.co.hbit.codedeck.parse.WifiSecurity
import za.co.hbit.codedeck.parse.maskWifiPassword
import za.co.hbit.codedeck.parse.parseContent

/** Shows everything a code holds, and only then offers to do something with it. */
@Composable
fun ResultModal(vm: MainViewModel, item: ScanItem, onClose: () -> Unit) {
    val content = remember(item.raw, item.format) { parseContent(item.raw, item.format) }
    val history by vm.history.collectAsStateWithLifecycle()
    val entry = item.historyId?.let { id -> history.firstOrNull { it.id == id } }
    var revealed by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    if (confirmDelete && entry != null) {
        ConfirmDialog(
            text = stringResource(R.string.delete_confirm),
            confirm = stringResource(R.string.delete),
            onConfirm = { vm.delete(entry.id); onClose() },
            onDismiss = { confirmDelete = false },
        )
    }

    AppModal(
        title = stringResource(content.type.label),
        subtitle = "${item.format.label} · ${Dates.dateTime(item.time)}",
        onClose = onClose,
        headerActions = {
            if (entry != null) {
                IconButton(onClick = { vm.setFavourite(entry.id, !entry.favourite) }) {
                    Icon(
                        painterResource(if (entry.favourite) R.drawable.ic_star else R.drawable.ic_star_outline),
                        stringResource(if (entry.favourite) R.string.favourite_remove else R.string.favourite_add),
                        tint = if (entry.favourite) Color(0xFFFFB300) else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        },
        actions = {
            ContentActions(content, item.raw)
            if (entry != null) {
                TextButton(onClick = { confirmDelete = true }) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            }
        },
    ) {
        SelectionContainer {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ContentFields(content, revealed, onReveal = { revealed = !revealed })
                // A Wi-Fi code's text holds the password, so it is masked until shown.
                val raw = if (content is Content.Wifi && !revealed) maskWifiPassword(item.raw) else item.raw
                RawBox(Chars.visible(raw))
                Field(stringResource(R.string.field_source), stringResource(item.source.label))
            }
        }
    }
}

@Composable
fun Field(label: String, value: String, mono: Boolean = false) {
    if (value.isEmpty()) return
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
                textDirection = TextDirection.Content,
            ),
        )
    }
}

@Composable
private fun Warning(text: String) {
    val shape = RoundedCornerShape(10.dp)
    Text(
        "⚠ $text",
        Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.errorContainer, shape)
            .padding(12.dp),
        color = MaterialTheme.colorScheme.onErrorContainer,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun RawBox(raw: String) {
    Column {
        Text(
            stringResource(R.string.raw_content),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val shape = RoundedCornerShape(10.dp)
        Text(
            raw,
            Modifier.fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                .padding(10.dp),
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
        )
    }
}

@Composable
private fun ContentFields(content: Content, revealed: Boolean, onReveal: () -> Unit) {
    when (content) {
        is Content.Url -> {
            if (content.international) Warning(stringResource(R.string.warn_international))
            if (content.userInfo) Warning(stringResource(R.string.warn_userinfo, content.unicodeHost))
            if (content.hiddenCharacters) Warning(stringResource(R.string.warn_hidden))
            Column {
                Text(
                    stringResource(R.string.field_site),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    content.unicodeHost,
                    style = MaterialTheme.typography.headlineSmall.copy(textDirection = TextDirection.Ltr),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            // Both forms, unless the name could not be decoded and they are the same.
            if (content.international && content.unicodeHost != content.asciiHost) {
                Field(stringResource(R.string.field_shown_as), content.unicodeHost, mono = true)
                Field(stringResource(R.string.field_punycode), content.asciiHost, mono = true)
            }
            Column {
                Text(
                    stringResource(R.string.field_full_link),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val emphasis = SpanStyle(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    background = MaterialTheme.colorScheme.primaryContainer,
                )
                Text(
                    buildAnnotatedString {
                        append(content.display)
                        addStyle(emphasis, content.hostStart, content.hostEnd)
                    },
                    style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                )
            }
        }

        is Content.Wifi -> {
            Field(stringResource(R.string.field_ssid), Chars.visible(content.ssid))
            Field(
                stringResource(R.string.field_security),
                when (content.security) {
                    WifiSecurity.OPEN -> stringResource(R.string.security_open)
                    WifiSecurity.WEP -> "WEP"
                    WifiSecurity.WPA -> "WPA/WPA2"
                    WifiSecurity.SAE -> "WPA3"
                    WifiSecurity.OTHER -> content.securityName
                },
            )
            if (content.password.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Field(
                            stringResource(R.string.field_password),
                            if (revealed) Chars.visible(content.password) else "••••••••",
                            mono = true,
                        )
                    }
                    TextButton(onClick = onReveal) {
                        Text(stringResource(if (revealed) R.string.password_hide else R.string.password_show))
                    }
                }
            }
            if (content.hidden) Field(stringResource(R.string.field_hidden_network), stringResource(R.string.yes))
            if (!LocalActions.current.canConnect(content)) {
                Text(stringResource(R.string.wifi_manual), style = MaterialTheme.typography.bodyMedium)
            }
        }

        is Content.Contact -> {
            Field(stringResource(R.string.field_name), Chars.visible(content.name))
            content.phones.forEach { Field(stringResource(R.string.field_phone), Chars.visible(it)) }
            content.emails.forEach { Field(stringResource(R.string.field_email), Chars.visible(it)) }
            Field(stringResource(R.string.field_company), Chars.visible(content.organisation))
            Field(stringResource(R.string.field_job), Chars.visible(content.title))
            content.addresses.forEach { Field(stringResource(R.string.field_address), Chars.visible(it)) }
            content.urls.forEach { Field(stringResource(R.string.field_website), Chars.visible(it)) }
            Field(stringResource(R.string.field_note), Chars.visible(content.note))
        }

        is Content.Phone -> Field(stringResource(R.string.field_number), Chars.visible(content.number))
        is Content.Sms -> {
            Field(stringResource(R.string.field_number), Chars.visible(content.number))
            Field(stringResource(R.string.field_message), Chars.visible(content.body))
        }
        is Content.Email -> {
            Field(stringResource(R.string.field_to), Chars.visible(content.to))
            Field(stringResource(R.string.field_subject), Chars.visible(content.subject))
            Field(stringResource(R.string.field_message), Chars.visible(content.body))
        }
        is Content.Geo -> {
            Field(stringResource(R.string.field_coordinates), "${content.latitude}, ${content.longitude}")
            Field(stringResource(R.string.field_place), content.query)
        }
        is Content.Product -> Field(stringResource(R.string.field_code), content.code, mono = true)
        // The exact content below is all there is to show.
        is Content.OtherUri, is Content.Text -> Unit
    }
}

@Composable
private fun ContentActions(content: Content, raw: String) {
    val actions = LocalActions.current

    @Composable
    fun main(label: Int, onClick: () -> Unit) = Button(onClick = onClick) { Text(stringResource(label)) }

    @Composable
    fun other(label: Int, onClick: () -> Unit) = OutlinedButton(onClick = onClick) { Text(stringResource(label)) }

    @Composable
    fun copyAndShare() {
        other(R.string.copy) { actions.copy(raw) }
        other(R.string.share) { actions.share(raw) }
    }

    when (content) {
        is Content.Url -> {
            main(R.string.open) { actions.openUrl(content.open) }
            copyAndShare()
        }
        is Content.Wifi -> {
            if (actions.canConnect(content)) {
                main(R.string.wifi_connect) {
                    if (android.os.Build.VERSION.SDK_INT >= 30) actions.connect(content)
                }
            } else {
                main(R.string.wifi_settings) { actions.wifiSettings() }
            }
            if (content.password.isNotEmpty()) {
                other(R.string.wifi_copy_password) { actions.copy(content.password, sensitive = true) }
            }
        }
        is Content.Contact -> {
            main(R.string.add_contact) { actions.addContact(content) }
            copyAndShare()
        }
        is Content.Phone -> {
            main(R.string.dial) { actions.dial(content.number) }
            copyAndShare()
        }
        is Content.Sms -> {
            main(R.string.write_sms) { actions.sms(content) }
            copyAndShare()
        }
        is Content.Email -> {
            main(R.string.write_email) { actions.email(content) }
            copyAndShare()
        }
        is Content.Geo -> {
            main(R.string.open_map) { actions.map(content) }
            copyAndShare()
        }
        is Content.Product -> {
            main(R.string.web_search) { actions.webSearch(content.code) }
            copyAndShare()
        }
        is Content.OtherUri -> {
            main(R.string.open_with) { actions.openWith(content.uri) }
            copyAndShare()
        }
        is Content.Text -> {
            copyAndShare()
            other(R.string.web_search) { actions.webSearch(content.text) }
        }
    }
}

/** All the codes found in one picture. */
@Composable
fun PicturesModal(vm: MainViewModel, items: List<ScanItem>, onClose: () -> Unit) {
    AppModal(title = stringResource(R.string.image_results_title, items.size), onClose = onClose, fill = true) {
        TableHeader {
            HeaderCell(stringResource(R.string.col_value), Modifier.weight(1f))
            HeaderCell(stringResource(R.string.col_format), Modifier.weight(0.45f))
        }
        LazyColumn {
            items(items) { item ->
                val content = remember(item) { parseContent(item.raw, item.format) }
                TableRow(onClick = { vm.open(Modal.Result(item)) }) {
                    ValueCell(Chars.visible(content.summary), stringResource(content.type.label))
                    Text(item.format.label, Modifier.weight(0.45f), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
