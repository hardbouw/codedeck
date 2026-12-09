package za.co.hbit.codedeck.scan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import za.co.hbit.codedeck.parse.CodeFormat

/** A code ML Kit found. [distance] is how far it is from the middle of the picture. */
data class Detected(val format: CodeFormat, val value: String, val distance: Float) {
    val key: String get() = "${format.name}\u0000$value"
}

object Decoder {
    private val formats = mapOf(
        Barcode.FORMAT_QR_CODE to CodeFormat.QR,
        Barcode.FORMAT_EAN_13 to CodeFormat.EAN_13,
        Barcode.FORMAT_EAN_8 to CodeFormat.EAN_8,
        Barcode.FORMAT_UPC_A to CodeFormat.UPC_A,
        Barcode.FORMAT_UPC_E to CodeFormat.UPC_E,
        Barcode.FORMAT_CODE_128 to CodeFormat.CODE_128,
        Barcode.FORMAT_CODE_39 to CodeFormat.CODE_39,
        Barcode.FORMAT_CODE_93 to CodeFormat.CODE_93,
        Barcode.FORMAT_ITF to CodeFormat.ITF,
        Barcode.FORMAT_CODABAR to CodeFormat.CODABAR,
        Barcode.FORMAT_DATA_MATRIX to CodeFormat.DATA_MATRIX,
        Barcode.FORMAT_PDF417 to CodeFormat.PDF417,
        Barcode.FORMAT_AZTEC to CodeFormat.AZTEC,
    )

    private const val LARGEST_SIDE = 4096

    fun scanner(): BarcodeScanner {
        val all = formats.keys.toIntArray()
        return BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder().setBarcodeFormats(all[0], *all.copyOfRange(1, all.size)).build(),
        )
    }

    /** Blocks until ML Kit answers, so call it off the main thread. */
    fun scan(scanner: BarcodeScanner, image: InputImage, width: Int, height: Int): List<Detected> =
        Tasks.await(scanner.process(image)).mapNotNull { code ->
            val value = code.rawValue ?: code.rawBytes?.toString(Charsets.ISO_8859_1)
            if (value.isNullOrEmpty()) return@mapNotNull null
            val box = code.boundingBox
            val distance = if (box == null) {
                Float.MAX_VALUE
            } else {
                val dx = box.exactCenterX() - width / 2f
                val dy = box.exactCenterY() - height / 2f
                dx * dx + dy * dy
            }
            Detected(formats[code.format] ?: CodeFormat.UNKNOWN, value, distance)
        }

    /**
     * All codes in a picture the user chose. ML Kit only reads dark-on-light codes, so the
     * picture is read a second time with its colours inverted.
     */
    fun scanPicture(context: Context, uri: Uri): List<Detected> {
        val bitmap = onWhite(load(context, uri))
        val scanner = scanner()
        try {
            val normal = scan(scanner, InputImage.fromBitmap(bitmap, 0), bitmap.width, bitmap.height)
            val inverted = scan(scanner, InputImage.fromBitmap(invert(bitmap), 0), bitmap.width, bitmap.height)
            return (normal + inverted).distinctBy { it.key }
        } finally {
            scanner.close()
        }
    }

    private fun load(context: Context, uri: Uri): Bitmap {
        if (Build.VERSION.SDK_INT >= 28) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = maxOf(info.size.width, info.size.height)
                if (longest > LARGEST_SIDE) {
                    decoder.setTargetSize(
                        info.size.width * LARGEST_SIDE / longest,
                        info.size.height * LARGEST_SIDE / longest,
                    )
                }
            }
        }
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, options) }
        options.inSampleSize = 1
        while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize > LARGEST_SIDE) options.inSampleSize *= 2
        options.inJustDecodeBounds = false
        return context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, options) }
            ?: error("Not a picture")
    }

    /** A transparent background would otherwise read as black behind a black code. */
    private fun onWhite(source: Bitmap): Bitmap = draw(source, null)

    private fun invert(source: Bitmap): Bitmap = draw(
        source,
        Paint().apply {
            colorFilter = ColorMatrixColorFilter(
                ColorMatrix(
                    floatArrayOf(
                        -1f, 0f, 0f, 0f, 255f,
                        0f, -1f, 0f, 0f, 255f,
                        0f, 0f, -1f, 0f, 255f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                ),
            )
        },
    )

    private fun draw(source: Bitmap, paint: Paint?): Bitmap {
        val result = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        Canvas(result).apply {
            drawColor(Color.WHITE)
            drawBitmap(source, 0f, 0f, paint)
        }
        return result
    }
}
