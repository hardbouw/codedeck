package za.co.hbit.codedeck.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import za.co.hbit.codedeck.R
import za.co.hbit.codedeck.generate.GenerateError
import za.co.hbit.codedeck.generate.GenerateException
import za.co.hbit.codedeck.generate.GenerateKind
import za.co.hbit.codedeck.generate.generate
import za.co.hbit.codedeck.generate.toBitmap
import za.co.hbit.codedeck.history.Source
import za.co.hbit.codedeck.parse.Ean
import za.co.hbit.codedeck.parse.WifiSecurity

private val kinds = listOf(
    GenerateKind.TEXT to R.string.gen_text,
    GenerateKind.URL to R.string.gen_url,
    GenerateKind.WIFI to R.string.gen_wifi,
    GenerateKind.CONTACT to R.string.gen_contact,
    GenerateKind.CODE_128 to R.string.gen_code128,
    GenerateKind.EAN_13 to R.string.gen_ean13,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GenerateModal(vm: MainViewModel, onClose: () -> Unit) {
    val actions = LocalActions.current
    val form = vm.form
    val result = remember(form) { runCatching { generate(form).let { it to it.symbol.toBitmap() } } }
    val made = result.getOrNull()
    val error = (result.exceptionOrNull() as? GenerateException)?.error

    fun item() = made?.first?.let { ScanItem(it.format, it.value, System.currentTimeMillis(), Source.GENERATED) }

    AppModal(title = stringResource(R.string.generate_title), onClose = onClose, fill = true) {
        // The buttons scroll with the form, so the keyboard can't cover the whole popup in landscape.
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((kind, label) in kinds) {
                    FilterChip(
                        selected = form.kind == kind,
                        onClick = { vm.form = vm.form.copy(kind = kind) },
                        label = { Text(stringResource(label)) },
                    )
                }
            }
            when (form.kind) {
                GenerateKind.TEXT -> Input(form.text, R.string.field_text, lines = 3) { vm.form = vm.form.copy(text = it) }
                GenerateKind.URL -> Input(form.url, R.string.gen_url, KeyboardType.Uri) { vm.form = vm.form.copy(url = it) }
                GenerateKind.WIFI -> {
                    Input(form.ssid, R.string.field_ssid) { vm.form = vm.form.copy(ssid = it) }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for ((security, name) in listOf(
                            WifiSecurity.WPA to "WPA/WPA2",
                            WifiSecurity.SAE to "WPA3",
                            WifiSecurity.WEP to "WEP",
                            WifiSecurity.OPEN to stringResource(R.string.security_open),
                        )) {
                            FilterChip(
                                selected = form.security == security,
                                onClick = { vm.form = vm.form.copy(security = security) },
                                label = { Text(name) },
                            )
                        }
                    }
                    if (form.security != WifiSecurity.OPEN) {
                        Input(form.password, R.string.field_password, KeyboardType.Password) {
                            vm.form = vm.form.copy(password = it)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(form.hidden, onCheckedChange = { vm.form = vm.form.copy(hidden = it) })
                        Text(stringResource(R.string.field_hidden_network))
                    }
                }
                GenerateKind.CONTACT -> {
                    Input(form.name, R.string.field_name, capitalise = KeyboardCapitalization.Words) {
                        vm.form = vm.form.copy(name = it)
                    }
                    Input(form.phone, R.string.field_phone, KeyboardType.Phone) { vm.form = vm.form.copy(phone = it) }
                    Input(form.email, R.string.field_email, KeyboardType.Email) { vm.form = vm.form.copy(email = it) }
                    Input(form.company, R.string.field_company, capitalise = KeyboardCapitalization.Words) {
                        vm.form = vm.form.copy(company = it)
                    }
                    Input(form.website, R.string.field_website, KeyboardType.Uri) { vm.form = vm.form.copy(website = it) }
                }
                GenerateKind.CODE_128 -> Input(form.code128, R.string.field_text, KeyboardType.Ascii) {
                    vm.form = vm.form.copy(code128 = it)
                }
                GenerateKind.EAN_13 -> Input(form.ean, R.string.gen_digits, KeyboardType.Number) {
                    vm.form = vm.form.copy(ean = it)
                }
            }

            if (made != null) {
                val bitmap = made.second
                Image(
                    bitmap.asImageBitmap(),
                    contentDescription = stringResource(R.string.gen_preview),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                        .widthIn(max = 320.dp).heightIn(max = 320.dp)
                        .background(Color.White, RoundedCornerShape(4.dp)),
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.Low,
                )
            } else if (error != null) {
                val message = when (error) {
                    GenerateError.EMPTY -> stringResource(R.string.gen_err_empty)
                    GenerateError.NOT_ASCII -> stringResource(R.string.gen_err_ascii)
                    GenerateError.TOO_LONG -> stringResource(R.string.gen_err_long)
                    GenerateError.EAN_DIGITS -> stringResource(R.string.gen_err_ean_digits)
                    GenerateError.WIFI_PASSWORD -> stringResource(R.string.gen_err_wifi_password)
                    GenerateError.EAN_CHECK -> stringResource(
                        R.string.gen_err_ean_check,
                        Ean.checkDigit(form.ean.filter { it in '0'..'9' }.take(12)).toString(),
                    )
                }
                Text(
                    message,
                    color = if (error == GenerateError.EMPTY) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                )
            }

            Row(
                Modifier.align(Alignment.CenterHorizontally),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    enabled = made != null,
                    onClick = {
                        val bitmap = made?.second
                        val item = item()
                        if (bitmap != null && item != null) {
                            vm.pendingPng = bitmap to item
                            actions.requestPictureStorage()
                        }
                    },
                ) { Text(stringResource(R.string.gen_save)) }
                OutlinedButton(
                    enabled = made != null,
                    onClick = {
                        val bitmap = made?.second
                        val item = item()
                        if (bitmap != null && item != null) {
                            actions.sharePng(fileName("code", "png"), bitmap)
                            vm.recordGenerated(item)
                        }
                    },
                ) { Text(stringResource(R.string.share)) }
            }
        }
    }
}

@Composable
private fun Input(
    value: String,
    label: Int,
    keyboard: KeyboardType = KeyboardType.Text,
    lines: Int = 1,
    capitalise: KeyboardCapitalization = KeyboardCapitalization.None,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(label)) },
        singleLine = lines == 1,
        minLines = lines,
        maxLines = if (lines == 1) 1 else 8,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, capitalization = capitalise),
    )
}
