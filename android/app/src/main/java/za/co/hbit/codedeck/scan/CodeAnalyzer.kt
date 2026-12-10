package za.co.hbit.codedeck.scan

import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.common.InputImage

/**
 * Reads camera frames with ML Kit (which reads light-on-dark QR codes itself), and with zxing-cpp
 * when ML Kit finds nothing.
 *
 * ML Kit also asks for zoom when it sees a code too small to read: [onZoom] gets the ratio, on the
 * main thread. [maxZoom] is the camera's largest zoom ratio, read once the camera is running.
 */
class CodeAnalyzer(
    private val isActive: () -> Boolean,
    private val onFrame: (List<Detected>) -> Unit,
    private val maxZoom: () -> Float,
    private val onZoom: (Float) -> Unit,
) : ImageAnalysis.Analyzer, AutoCloseable {
    // Made on the first frame, when the camera's zoom range is known, and again if it changes.
    private var scanner: BarcodeScanner? = null
    private var scannerZoom = 0f
    private val backup = Decoder.backup()
    private val main = Handler(Looper.getMainLooper())

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(image: ImageProxy) {
        image.use {
            val frame = image.image ?: return
            if (!isActive()) return
            val zoom = maxZoom()
            val reader = scanner?.takeIf { zoom == scannerZoom } ?: Decoder.scanner(zoom) { ratio ->
                main.post { onZoom(ratio) }
                true
            }.also {
                scanner?.close()
                scanner = it
                scannerZoom = zoom
            }
            val rotation = image.imageInfo.rotationDegrees
            val turned = rotation == 90 || rotation == 270
            val width = if (turned) image.height else image.width
            val height = if (turned) image.width else image.height
            try {
                val codes = Decoder.scan(reader, InputImage.fromMediaImage(frame, rotation), width, height)
                    .ifEmpty { Decoder.fromBackup(backup.read(image), width, height) }
                val sorted = codes.sortedBy { it.distance }
                main.post { onFrame(sorted) }
            } catch (e: Exception) {
                Log.w("CodeDeck", "Frame not read", e)
            }
        }
    }

    override fun close() {
        scanner?.close()
    }
}
