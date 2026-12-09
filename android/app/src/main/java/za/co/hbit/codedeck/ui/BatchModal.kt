package za.co.hbit.codedeck.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import za.co.hbit.codedeck.R
import za.co.hbit.codedeck.history.Source
import za.co.hbit.codedeck.parse.Chars
import za.co.hbit.codedeck.parse.parseContent
import za.co.hbit.codedeck.scan.Batch

@Composable
fun BatchModal(vm: MainViewModel, onClose: () -> Unit) {
    val actions = LocalActions.current
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    if (confirmClear) {
        ConfirmDialog(
            text = stringResource(R.string.batch_clear_confirm),
            confirm = stringResource(R.string.batch_clear),
            onConfirm = { vm.clearBatch(); onClose() },
            onDismiss = { confirmClear = false },
        )
    }
    val rows = vm.batch
    AppModal(
        title = stringResource(R.string.batch_title),
        subtitle = stringResource(R.string.batch_summary, Batch.total(rows), rows.size),
        onClose = onClose,
        fill = true,
        actions = {
            TextButton(
                enabled = rows.isNotEmpty(),
                onClick = {
                    vm.pendingCsv = vm.batchCsv()
                    actions.saveCsv(fileName("batch"))
                },
            ) { Text(stringResource(R.string.export_csv)) }
            TextButton(enabled = rows.isNotEmpty(), onClick = { actions.shareCsv(fileName("batch"), vm.batchCsv()) }) {
                Text(stringResource(R.string.share))
            }
            TextButton(enabled = rows.isNotEmpty(), onClick = { confirmClear = true }) {
                Text(stringResource(R.string.batch_clear), color = MaterialTheme.colorScheme.error)
            }
        },
    ) {
        TableHeader {
            HeaderCell(stringResource(R.string.col_value), Modifier.weight(1f))
            HeaderCell(stringResource(R.string.col_format), Modifier.width(84.dp))
            HeaderCell(stringResource(R.string.col_count), Modifier.width(52.dp))
        }
        if (rows.isEmpty()) EmptyNote(stringResource(R.string.batch_empty))
        LazyColumn(Modifier.fillMaxWidth()) {
            items(rows, key = { it.id }) { row ->
                val content = remember(row.format, row.value) { parseContent(row.value, row.format) }
                TableRow(onClick = { vm.open(Modal.Result(ScanItem(row.format, row.value, row.time, Source.CAMERA))) }) {
                    ValueCell(Chars.visible(content.summary), stringResource(content.type.label))
                    Text(row.format.label, Modifier.width(84.dp), style = MaterialTheme.typography.bodySmall)
                    Text(
                        row.count.toString(),
                        Modifier.width(52.dp).padding(end = 4.dp),
                        textAlign = TextAlign.End,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }
}
