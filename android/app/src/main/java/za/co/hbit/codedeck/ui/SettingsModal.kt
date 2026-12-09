package za.co.hbit.codedeck.ui

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import za.co.hbit.codedeck.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsModal(vm: MainViewModel, onClose: () -> Unit) {
    val settings = vm.settings
    AppModal(title = stringResource(R.string.settings_title), onClose = onClose) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
            Toggle(R.string.set_beep, settings.beep) { on -> vm.updateSettings { it.copy(beep = on) } }
            Toggle(R.string.set_vibrate, settings.vibrate) { on -> vm.updateSettings { it.copy(vibrate = on) } }
            Toggle(R.string.set_dedupe, settings.dedupe, R.string.set_dedupe_hint) { on ->
                vm.updateSettings { it.copy(dedupe = on) }
            }
            Heading(R.string.set_default_mode)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                listOf(false to R.string.mode_single, true to R.string.mode_batch).forEachIndexed { index, (batch, label) ->
                    SegmentedButton(
                        selected = settings.defaultBatch == batch,
                        onClick = { vm.updateSettings { it.copy(defaultBatch = batch) } },
                        shape = SegmentedButtonDefaults.itemShape(index, 2),
                    ) { Text(stringResource(label)) }
                }
            }

            Heading(R.string.set_language)
            // "" follows the phone's language.
            val current = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-').substringBefore(',')
            for ((tag, label) in listOf("" to R.string.lang_system, "en" to R.string.lang_en, "af" to R.string.lang_af)) {
                Row(
                    Modifier.fillMaxWidth()
                        .selectable(selected = current == tag, role = Role.RadioButton) {
                            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
                        }
                        .heightIn(min = 48.dp).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RadioButton(selected = current == tag, onClick = null)
                    Text(stringResource(label))
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            OutlinedButton(
                onClick = { vm.open(Modal.About) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            ) { Text(stringResource(R.string.about)) }
        }
    }
}

@Composable
private fun Heading(text: Int) {
    Text(
        stringResource(text),
        Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun Toggle(label: Int, checked: Boolean, hint: Int? = null, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(label))
            if (hint != null) {
                Text(
                    stringResource(hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}
