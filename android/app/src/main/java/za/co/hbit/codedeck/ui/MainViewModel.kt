package za.co.hbit.codedeck.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.provider.DocumentsContract
import android.os.Vibrator
import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import za.co.hbit.codedeck.R
import za.co.hbit.codedeck.export.Csv
import za.co.hbit.codedeck.export.CsvRow
import za.co.hbit.codedeck.generate.GenerateForm
import za.co.hbit.codedeck.history.HistoryDb
import za.co.hbit.codedeck.history.HistoryEntry
import za.co.hbit.codedeck.history.Source
import za.co.hbit.codedeck.parse.CodeFormat
import za.co.hbit.codedeck.scan.Batch
import za.co.hbit.codedeck.scan.BatchRow
import za.co.hbit.codedeck.scan.BatchStore
import za.co.hbit.codedeck.scan.Decoder
import za.co.hbit.codedeck.scan.Detected
import za.co.hbit.codedeck.scan.ScanGate
import za.co.hbit.codedeck.settings.Settings
import za.co.hbit.codedeck.settings.SettingsStore

/** One scanned or made value. [historyId] is set when it can be starred or deleted. */
data class ScanItem(
    val format: CodeFormat,
    val raw: String,
    val time: Long,
    val source: Source,
    val historyId: Long? = null,
)

/** The popups over the scanner, newest on top. */
sealed interface Modal {
    data class Result(val item: ScanItem) : Modal
    data class Pictures(val items: List<ScanItem>) : Modal
    data object Batch : Modal
    data object History : Modal
    data object Generate : Modal
    data object Settings : Modal
    data object About : Modal
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = HistoryDb.get(application).dao()
    private val settingsStore = SettingsStore(application)
    private val batchStore = BatchStore(application)
    private val disk = Dispatchers.IO.limitedParallelism(1)

    val history = dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    var settings by mutableStateOf(Settings())
        private set

    val modals = mutableStateListOf<Modal>()

    var batchMode by mutableStateOf(false)
        private set
    var batch by mutableStateOf(emptyList<BatchRow>())
        private set
    var lastInBatch by mutableStateOf<BatchRow?>(null)
        private set

    var readingPicture by mutableStateOf(false)
        private set

    var historyQuery by mutableStateOf("")
    var favouritesOnly by mutableStateOf(false)
    var form by mutableStateOf(GenerateForm())

    /** Waiting for the user to pick a file, or to grant the storage permission. */
    var pendingCsv: String? = null
    var pendingPng: Pair<Bitmap, ScanItem>? = null

    /** Messages to show, as string ids so they come out in the app's language. */
    private val messageChannel = Channel<Int>(Channel.BUFFERED)
    val messages = messageChannel.receiveAsFlow()

    private val gate = ScanGate()
    private var inView = emptyList<String>()

    /** Read by the camera thread. False while a popup is open. */
    @Volatile
    var scanning = true
        private set

    private var tone: ToneGenerator? = null

    init {
        val saved = batchStore.load()
        if (saved != null) {
            batch = saved.rows
            lastInBatch = saved.rows.lastOrNull()
        }
        viewModelScope.launch {
            val first = settingsStore.settings.first()
            settings = first
            batchMode = if (saved != null && saved.rows.isNotEmpty()) saved.batchMode else first.defaultBatch
            settingsStore.settings.collect { settings = it }
        }
    }

    override fun onCleared() {
        tone?.release()
    }

    fun message(@StringRes id: Int) {
        messageChannel.trySend(id)
    }

    // Popups

    fun open(modal: Modal) {
        modals.add(modal)
        updateScanning()
    }

    fun close(modal: Modal) {
        val index = modals.lastIndexOf(modal)
        if (index >= 0) modals.removeAt(index)
        if (modals.isEmpty()) {
            // The code that was just shown may still be in view. In single mode it has to leave
            // the picture before it opens again.
            gate.hold(inView, SystemClock.elapsedRealtime(), untilGone = !batchMode)
        }
        updateScanning()
    }

    private fun updateScanning() {
        scanning = modals.isEmpty() && !readingPicture
    }

    // Scanning

    fun onFrame(codes: List<Detected>) {
        if (!scanning) return
        val now = SystemClock.elapsedRealtime()
        val keys = codes.map { it.key }
        val accepted = gate.frame(keys, now).toSet()
        inView = keys
        if (accepted.isEmpty()) return
        val fresh = codes.filter { it.key in accepted }.distinctBy { it.key }
        feedback()
        if (batchMode) addToBatch(fresh) else showScan(fresh.first())
    }

    private fun showScan(code: Detected) {
        scanning = false
        val time = System.currentTimeMillis()
        viewModelScope.launch {
            val id = dao.record(code.format, code.value, Source.CAMERA, time)
            open(Modal.Result(ScanItem(code.format, code.value, time, Source.CAMERA, id)))
        }
    }

    private fun addToBatch(codes: List<Detected>) {
        val time = System.currentTimeMillis()
        for (code in codes) {
            batch = Batch.add(batch, code.format, code.value, time, settings.dedupe)
            lastInBatch = if (settings.dedupe) {
                batch.first { it.format == code.format && it.value == code.value }
            } else {
                batch.last()
            }
        }
        saveBatch()
        viewModelScope.launch {
            for (code in codes) dao.record(code.format, code.value, Source.CAMERA, time)
        }
    }

    fun chooseBatchMode(on: Boolean) {
        batchMode = on
        saveBatch()
    }

    fun clearBatch() {
        batch = emptyList()
        lastInBatch = null
        gate.clear()
        saveBatch()
    }

    private fun saveBatch() {
        val saved = BatchStore.Saved(batchMode, batch)
        viewModelScope.launch(disk) { batchStore.save(saved) }
    }

    private fun feedback() {
        val context = getApplication<Application>()
        if (settings.vibrate) {
            @Suppress("DEPRECATION")
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= 29) {
                vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
            } else {
                vibrator.vibrate(VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
        if (settings.beep) {
            runCatching {
                val generator = tone ?: ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80).also { tone = it }
                generator.startTone(ToneGenerator.TONE_PROP_BEEP, 120)
            }
        }
    }

    // Scan from a picture

    fun readPicture(uri: Uri) {
        if (readingPicture) return
        readingPicture = true
        updateScanning()
        viewModelScope.launch {
            val found = runCatching {
                withContext(Dispatchers.IO) { Decoder.scanPicture(getApplication(), uri) }
            }.onFailure { Log.w("CodeDeck", "Picture not read", it) }
            val codes = found.getOrNull()
            val time = System.currentTimeMillis()
            when {
                codes == null -> message(R.string.image_failed)
                codes.isEmpty() -> message(R.string.image_none)
                else -> {
                    val items = codes.map {
                        val id = dao.record(it.format, it.value, Source.IMAGE, time)
                        ScanItem(it.format, it.value, time, Source.IMAGE, id)
                    }
                    open(if (items.size == 1) Modal.Result(items[0]) else Modal.Pictures(items))
                }
            }
            readingPicture = false
            updateScanning()
        }
    }

    // History

    fun setFavourite(id: Long, favourite: Boolean) {
        viewModelScope.launch { dao.setFavourite(id, favourite) }
    }

    fun delete(id: Long) {
        viewModelScope.launch { dao.delete(id) }
    }

    fun clearHistory() {
        viewModelScope.launch { dao.clear() }
    }

    fun recordGenerated(item: ScanItem) {
        viewModelScope.launch { dao.record(item.format, item.raw, Source.GENERATED, item.time) }
    }

    // Export

    fun batchCsv(): String = Csv.build(batch.map { CsvRow(it.time, it.format, it.value, it.count) }, withCount = true)

    fun historyCsv(entries: List<HistoryEntry>): String =
        Csv.build(entries.map { CsvRow(it.timestamp, CodeFormat.fromName(it.format), it.raw) }, withCount = false)

    fun writeCsv(uri: Uri?) {
        val csv = pendingCsv
        pendingCsv = null
        if (uri == null) return
        if (csv == null) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { DocumentsContract.deleteDocument(getApplication<Application>().contentResolver, uri) }
            }
            message(R.string.save_failed)
            return
        }
        viewModelScope.launch {
            val ok = runCatching {
                withContext(Dispatchers.IO) {
                    // "wt" truncates, so an overwritten file keeps nothing of the old one.
                    checkNotNull(getApplication<Application>().contentResolver.openOutputStream(uri, "wt"))
                        .use { it.write(csv.toByteArray(Charsets.UTF_8)) }
                }
            }.isSuccess
            message(if (ok) R.string.exported else R.string.save_failed)
        }
    }

    // Settings

    fun updateSettings(change: (Settings) -> Settings) {
        val before = settings
        val after = change(before)
        settings = after
        if (before.defaultBatch != after.defaultBatch) chooseBatchMode(after.defaultBatch)
        viewModelScope.launch { settingsStore.update(change) }
    }
}
