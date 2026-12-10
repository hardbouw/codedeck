package za.co.hbit.codedeck.ui

import android.Manifest
import android.content.pm.PackageManager
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.TorchState
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import za.co.hbit.codedeck.R
import za.co.hbit.codedeck.parse.Chars
import za.co.hbit.codedeck.parse.parseContent
import za.co.hbit.codedeck.scan.Batch
import za.co.hbit.codedeck.scan.CodeAnalyzer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

private val Scrim = Color(0xB3000000)

/** The main screen: the camera, with the controls over it. */
@Composable
fun ScannerScreen(vm: MainViewModel, onPickPicture: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    fun hasCamera() = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    var granted by remember { mutableStateOf(hasCamera()) }
    var asked by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) {
        if (!granted && !asked) {
            asked = true
            permission.launch(Manifest.permission.CAMERA)
        }
    }
    // The permission may have been changed in Settings.
    LifecycleResumeEffect(Unit) {
        granted = hasCamera()
        onPauseOrDispose {}
    }

    val controller = remember { LifecycleCameraController(context) }
    var hasFlash by remember { mutableStateOf(false) }
    var torch by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var autoZoomed by remember { mutableStateOf(false) }

    // A zoom ML Kit asked for is for that one code: undo it once the code has been read.
    val idle = vm.modals.isEmpty()
    LaunchedEffect(idle) {
        if (!idle && autoZoomed) {
            controller.setZoomRatio(1f)
            autoZoomed = false
        }
    }

    DisposableEffect(owner, granted) {
        if (!granted) return@DisposableEffect onDispose {}
        val executor = Executors.newSingleThreadExecutor()
        // The controller may only be used on the main thread, so the camera thread reads this.
        val maxZoom = AtomicReference(1f)
        val analyzer = CodeAnalyzer(
            isActive = { vm.scanning },
            onFrame = vm::onFrame,
            maxZoom = maxZoom::get,
            onZoom = { ratio ->
                if (vm.scanning) {
                    controller.setZoomRatio(ratio)
                    autoZoomed = true
                }
            },
        )
        controller.setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
        controller.imageAnalysisBackpressureStrategy = ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST
        controller.imageAnalysisResolutionSelector = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
            .setResolutionStrategy(
                ResolutionStrategy(Size(1920, 1080), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER),
            )
            .build()
        controller.setImageAnalysisAnalyzer(executor, analyzer)
        controller.torchState.observe(owner) { torch = it == TorchState.ON }
        controller.zoomState.observe(owner) {
            hasFlash = controller.cameraInfo?.hasFlashUnit() == true
            maxZoom.set(it.maxZoomRatio)
        }
        controller.bindToLifecycle(owner)
        controller.initializationFuture.addListener({
            failed = runCatching {
                controller.initializationFuture.get()
                if (!controller.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                    controller.cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
                }
            }.isFailure
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            controller.clearImageAnalysisAnalyzer()
            controller.unbind()
            executor.execute { analyzer.close() }
            executor.shutdown()
        }
    }

    // The camera screen is dark in both themes.
    CodeDeckTheme(dark = true) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
            val landscape = maxWidth > maxHeight
            if (granted) {
                AndroidView(
                    factory = {
                        PreviewView(it).apply {
                            // A texture view resizes smoothly when the phone turns.
                            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            this.controller = controller
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
                // Keeps the clock and battery readable over a bright picture.
                Box(
                    Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars)
                        .background(Brush.verticalGradient(listOf(Scrim, Color.Transparent))),
                )
            }

            val middle: @Composable ColumnScope.() -> Unit = {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    when {
                        !granted -> PermissionCard(onAllow = { permission.launch(Manifest.permission.CAMERA) })
                        failed -> Hint(stringResource(R.string.camera_unavailable))
                        vm.readingPicture -> Unit
                        !vm.batchMode -> Box(Modifier.align(Alignment.BottomCenter).padding(8.dp)) {
                            Hint(stringResource(R.string.scan_hint))
                        }
                    }
                    if (vm.readingPicture) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(Modifier.height(8.dp))
                            Hint(stringResource(R.string.image_reading))
                        }
                    }
                }
            }
            val topBar: @Composable () -> Unit = {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp).heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.app_name),
                        Modifier.clip(RoundedCornerShape(8.dp)).background(Scrim).padding(horizontal = 10.dp, vertical = 4.dp),
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.weight(1f))
                    if (granted && hasFlash) {
                        IconButton(
                            onClick = { controller.enableTorch(!torch) },
                            modifier = Modifier.clip(RoundedCornerShape(24.dp)).background(Scrim),
                        ) {
                            Icon(
                                painterResource(if (torch) R.drawable.ic_torch_on else R.drawable.ic_torch_off),
                                stringResource(if (torch) R.string.torch_off else R.string.torch_on),
                                tint = if (torch) Color(0xFFFFD54F) else Color.White,
                            )
                        }
                    }
                }
            }

            // The control panels run under the system bars, so the camera never shows around them.
            if (landscape) {
                Row(Modifier.fillMaxSize()) {
                    Column(Modifier.weight(1f).fillMaxHeight().insets(WindowInsetsSides.Vertical + WindowInsetsSides.Start)) {
                        topBar()
                        middle()
                        if (vm.batchMode) BatchPanel(vm)
                    }
                    Column(
                        Modifier.fillMaxHeight().background(Scrim)
                            .insets(WindowInsetsSides.Vertical + WindowInsetsSides.End).width(208.dp)
                            .verticalScroll(rememberScrollState()).padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                    ) {
                        ModeSwitch(vm)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PictureButton(vm, onPickPicture, Modifier.weight(1f))
                            HistoryButton(vm, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GenerateButton(vm, Modifier.weight(1f))
                            SettingsButton(vm, Modifier.weight(1f))
                        }
                    }
                }
            } else {
                Column(Modifier.fillMaxSize().insets(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)) {
                    topBar()
                    middle()
                    if (vm.batchMode) BatchPanel(vm)
                    Column(
                        Modifier.fillMaxWidth().background(Scrim).insets(WindowInsetsSides.Bottom).padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ModeSwitch(vm, Modifier.widthIn(max = 360.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            PictureButton(vm, onPickPicture, Modifier.weight(1f))
                            HistoryButton(vm, Modifier.weight(1f))
                            GenerateButton(vm, Modifier.weight(1f))
                            SettingsButton(vm, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/** Keeps clear of the system bars and the camera cutout on the given sides. */
@Composable
private fun Modifier.insets(sides: WindowInsetsSides) = windowInsetsPadding(WindowInsets.safeDrawing.only(sides))

@Composable
private fun Hint(text: String) {
    Text(
        text,
        Modifier.clip(RoundedCornerShape(12.dp)).background(Scrim).padding(horizontal = 12.dp, vertical = 8.dp),
        color = Color.White,
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun PermissionCard(onAllow: () -> Unit) {
    val actions = LocalActions.current
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(24.dp).widthIn(max = 420.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.camera_denied_title),
            color = Color.White,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Text(stringResource(R.string.camera_denied_body), color = Color.White, textAlign = TextAlign.Center)
        Button(onClick = onAllow) { Text(stringResource(R.string.camera_allow)) }
        OutlinedButton(onClick = { actions.appSettings() }) { Text(stringResource(R.string.camera_settings)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModeSwitch(vm: MainViewModel, modifier: Modifier = Modifier) {
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        listOf(false to R.string.mode_single, true to R.string.mode_batch).forEachIndexed { index, (batch, label) ->
            SegmentedButton(
                selected = vm.batchMode == batch,
                onClick = { vm.chooseBatchMode(batch) },
                shape = SegmentedButtonDefaults.itemShape(index, 2),
            ) { Text(stringResource(label), maxLines = 1) }
        }
    }
}

/** The running count in batch mode, the last code and the way to the list. */
@Composable
private fun BatchPanel(vm: MainViewModel) {
    val last = vm.lastInBatch
    Row(
        Modifier.fillMaxWidth().padding(8.dp).clip(RoundedCornerShape(16.dp)).background(Scrim).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.batch_scanned, Batch.total(vm.batch)),
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            val summary = remember(last) {
                last?.let { Chars.visible(parseContent(it.value, it.format).summary) }
            }
            Text(
                summary ?: stringResource(R.string.batch_empty),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Spacer(Modifier.width(8.dp))
        Button(onClick = { vm.open(Modal.Batch) }, enabled = vm.batch.isNotEmpty()) {
            Text(stringResource(R.string.batch_finish))
        }
    }
}

@Composable
private fun ActionButton(icon: Int, label: Int, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).heightIn(min = 56.dp).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(24.dp), tint = Color.White)
        Text(
            stringResource(label),
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PictureButton(vm: MainViewModel, onPick: () -> Unit, modifier: Modifier) =
    ActionButton(R.drawable.ic_image, R.string.action_image, modifier) { if (!vm.readingPicture) onPick() }

@Composable
private fun HistoryButton(vm: MainViewModel, modifier: Modifier) =
    ActionButton(R.drawable.ic_history, R.string.action_history, modifier) { vm.open(Modal.History) }

@Composable
private fun GenerateButton(vm: MainViewModel, modifier: Modifier) =
    ActionButton(R.drawable.ic_generate, R.string.action_generate, modifier) { vm.open(Modal.Generate) }

@Composable
private fun SettingsButton(vm: MainViewModel, modifier: Modifier) =
    ActionButton(R.drawable.ic_settings, R.string.action_settings, modifier) { vm.open(Modal.Settings) }
