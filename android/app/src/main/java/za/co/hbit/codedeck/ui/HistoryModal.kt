package za.co.hbit.codedeck.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import za.co.hbit.codedeck.R
import za.co.hbit.codedeck.export.Dates
import za.co.hbit.codedeck.history.HistoryEntry
import za.co.hbit.codedeck.history.Source
import za.co.hbit.codedeck.parse.Chars
import za.co.hbit.codedeck.parse.CodeFormat
import za.co.hbit.codedeck.parse.parseContent

fun HistoryEntry.toItem() = ScanItem(CodeFormat.fromName(format), raw, timestamp, Source.fromKey(source), id)

@Composable
fun HistoryModal(vm: MainViewModel, onClose: () -> Unit) {
    val actions = LocalActions.current
    val all by vm.history.collectAsStateWithLifecycle()
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    if (confirmClear) {
        ConfirmDialog(
            text = stringResource(R.string.history_clear_confirm),
            confirm = stringResource(R.string.history_clear),
            onConfirm = { vm.clearHistory() },
            onDismiss = { confirmClear = false },
        )
    }
    val query = vm.historyQuery.trim()
    val shown = remember(all, query, vm.favouritesOnly) {
        all.filter { (!vm.favouritesOnly || it.favourite) && (query.isEmpty() || it.raw.contains(query, ignoreCase = true)) }
    }
    AppModal(
        title = stringResource(R.string.history_title),
        onClose = onClose,
        fill = true,
        actions = {
            TextButton(
                enabled = all.isNotEmpty(),
                onClick = {
                    vm.pendingCsv = vm.historyCsv(all)
                    actions.saveCsv(fileName("history"))
                },
            ) { Text(stringResource(R.string.export_csv)) }
            TextButton(enabled = all.isNotEmpty(), onClick = { actions.shareCsv(fileName("history"), vm.historyCsv(all)) }) {
                Text(stringResource(R.string.share))
            }
            TextButton(enabled = all.isNotEmpty(), onClick = { confirmClear = true }) {
                Text(stringResource(R.string.history_clear), color = MaterialTheme.colorScheme.error)
            }
        },
    ) {
        // The search box scrolls away with the rows, so a short landscape screen still shows a list.
        LazyColumn(Modifier.fillMaxWidth()) {
            item(key = "search") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = vm.historyQuery,
                        onValueChange = { vm.historyQuery = it },
                        modifier = Modifier.weight(1f),
                        label = { Text(stringResource(R.string.history_search)) },
                        singleLine = true,
                    )
                    FilterChip(
                        selected = vm.favouritesOnly,
                        onClick = { vm.favouritesOnly = !vm.favouritesOnly },
                        label = { Text(stringResource(R.string.history_favourites), maxLines = 1) },
                    )
                }
            }
            stickyHeader(key = "header") {
                TableHeader {
                    HeaderCell(stringResource(R.string.col_value), Modifier.weight(1f))
                    HeaderCell(stringResource(R.string.col_date), Modifier.width(80.dp))
                    HeaderCell("★", Modifier.width(40.dp))
                }
            }
            if (shown.isEmpty()) {
                item(key = "empty") {
                    EmptyNote(stringResource(if (all.isEmpty()) R.string.history_empty else R.string.history_no_match))
                }
            }
            items(shown, key = { it.id }) { entry ->
                val item = entry.toItem()
                val content = remember(entry.raw, entry.format) { parseContent(entry.raw, item.format) }
                TableRow(onClick = { vm.open(Modal.Result(item)) }) {
                    ValueCell(
                        Chars.visible(content.summary),
                        "${stringResource(content.type.label)} · ${item.format.label}",
                    )
                    Text(
                        Dates.date(entry.timestamp) + "\n" + Dates.time(entry.timestamp),
                        Modifier.width(80.dp),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    IconButton(onClick = { vm.setFavourite(entry.id, !entry.favourite) }, Modifier.size(40.dp)) {
                        Icon(
                            painterResource(if (entry.favourite) R.drawable.ic_star else R.drawable.ic_star_outline),
                            stringResource(if (entry.favourite) R.string.favourite_remove else R.string.favourite_add),
                            tint = if (entry.favourite) Color(0xFFFFB300) else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
