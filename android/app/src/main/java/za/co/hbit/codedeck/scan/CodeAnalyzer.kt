package za.co.hbit.codedeck.scan

import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage

/** Reads camera frames. ML Kit reads light-on-dark QR codes itself, so one pass is enough. */
class CodeAnalyzer(
    private val isActive: () -> Boolean,
    private val onFrame: (List<Detected>) -> Unit,
) : ImageAnalysis.Analyzer, AutoCloseable {
    private val scanner = Decoder.scanner()
    private val main = Handler(Looper.getMainLooper())

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(image: ImageProxy) {
        image.use {
            val frame = image.image ?: return
            if (!isActive()) return
            val rotation = image.imageInfo.rotationDegrees
            val turned = rotation == 90 || rotation == 270
            val width = if (turned) image.height else image.width
            val height = if (turned) image.width else image.height
            try {
                val codes = Decoder.scan(scanner, InputImage.fromMediaImage(frame, rotation), width, height)
                val sorted = codes.sortedBy { it.distance }
                main.post { onFrame(sorted) }
            } catch (e: Exception) {
                Log.w("CodeDeck", "Frame not read", e)
            }
        }
    }

    override fun close() = scanner.close()
}
