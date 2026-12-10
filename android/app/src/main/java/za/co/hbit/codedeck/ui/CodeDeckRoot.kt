package za.co.hbit.codedeck.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import za.co.hbit.codedeck.R
import za.co.hbit.codedeck.generate.savePng
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The scanner, with the open popups stacked over it. */
@Composable
fun CodeDeckRoot(vm: MainViewModel) {
    val context = LocalContext.current

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.readPicture(uri)
    }
    val createCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        vm.writeCsv(uri)
    }
    val addWifi = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (Build.VERSION.SDK_INT < 30) return@rememberLauncherForActivityResult
        val outcome = result.data?.getIntegerArrayListExtra(Settings.EXTRA_WIFI_NETWORK_RESULT_LIST)?.firstOrNull()
        vm.message(
            when {
                result.resultCode != Activity.RESULT_OK -> R.string.wifi_cancelled
                outcome == Settings.ADD_WIFI_RESULT_ALREADY_EXISTS -> R.string.wifi_exists
                outcome == Settings.ADD_WIFI_RESULT_ADD_OR_UPDATE_FAILED -> R.string.wifi_failed
                else -> R.string.wifi_saved
            },
        )
    }

    val scope = rememberCoroutineScope()

    fun savePending() {
        val (bitmap, item) = vm.pendingPng ?: return
        vm.pendingPng = null
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching { savePng(context, bitmap, fileName("code", "png")) }.isSuccess
            }
            if (saved) vm.recordGenerated(item)
            vm.message(if (saved) R.string.saved_picture else R.string.save_failed)
        }
    }

    val storage = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) savePending() else vm.message(R.string.storage_denied)
    }

    val actions = remember(context) {
        AppActions(
            context = context,
            scope = scope,
            addWifi = { addWifi.launch(it) },
            createCsv = { createCsv.launch(it) },
            askToSavePictures = {
                val permission = Manifest.permission.WRITE_EXTERNAL_STORAGE
                if (Build.VERSION.SDK_INT >= 29 ||
                    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
                ) {
                    savePending()
                } else {
                    storage.launch(permission)
                }
            },
        )
    }

    LaunchedEffect(context) {
        vm.messages.collect { actions.toast(it) }
    }

    CompositionLocalProvider(LocalActions provides actions) {
        ScannerScreen(vm) {
            runCatching { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                .onFailure { vm.message(R.string.no_app) }
        }
        vm.modals.forEachIndexed { index, modal ->
            key(index) {
                val close = { vm.close(modal) }
                when (modal) {
                    is Modal.Result -> ResultModal(vm, modal.item, close)
                    is Modal.Pictures -> PicturesModal(vm, modal.items, close)
                    Modal.Batch -> BatchModal(vm, close)
                    Modal.History -> HistoryModal(vm, close)
                    Modal.Generate -> GenerateModal(vm, close)
                    Modal.Settings -> SettingsModal(vm, close)
                    Modal.About -> AboutModal(close)
                }
            }
        }
    }
}
