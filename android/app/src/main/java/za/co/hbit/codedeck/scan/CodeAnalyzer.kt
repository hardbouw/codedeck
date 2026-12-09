package za.co.hbit.codedeck.scan

import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage

/**
 * Reads camera frames. Frames with nothing in them are read a second time inverted, because
 * ML Kit does not see light-on-dark codes.
 */
class CodeAnalyzer(
    private val isActive: () -> Boolean,
    private val onFrame: (List<Detected>) -> Unit,
) : ImageAnalysis.Analyzer, AutoCloseable {
    private val scanner = Decoder.scanner()
    private val main = Handler(Looper.getMainLooper())
    private var buffer = ByteArray(0)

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
                var codes = Decoder.scan(scanner, InputImage.fromMediaImage(frame, rotation), width, height)
                if (codes.isEmpty()) codes = Decoder.scan(scanner, inverted(image, rotation), width, height)
                val sorted = codes.sortedBy { it.distance }
                main.post { onFrame(sorted) }
            } catch (e: Exception) {
                Log.w("CodeDeck", "Frame not read", e)
            }
        }
    }

    /** The frame's brightness plane, inverted, with neutral colour, as NV21. */
    private fun inverted(image: ImageProxy, rotation: Int): InputImage {
        val width = image.width
        val height = image.height
        val size = width * height * 3 / 2
        if (buffer.size != size) buffer = ByteArray(size).also { it.fill(128.toByte(), width * height, size) }
        val plane = image.planes[0]
        val source = plane.buffer
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        val row = ByteArray((width - 1) * pixelStride + 1)
        for (y in 0 until height) {
            source.position(y * rowStride)
            source.get(row)
            val start = y * width
            for (x in 0 until width) buffer[start + x] = (255 - (row[x * pixelStride].toInt() and 0xFF)).toByte()
        }
        return InputImage.fromByteArray(buffer, width, height, rotation, InputImage.IMAGE_FORMAT_NV21)
    }

    override fun close() = scanner.close()
}
