package za.co.hbit.codedeck.scan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.ZoomSuggestionOptions
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import za.co.hbit.codedeck.parse.CodeFormat
import zxingcpp.BarcodeReader

/** A code that was read. [distance] is how far it is from the middle of the picture. */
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

    /**
     * zxing-cpp, the second reader. ML Kit misses some worn or badly printed codes that zxing-cpp
     * reads, such as a small QR code printed hard against the edge of a parcel label (no quiet
     * zone) and photographed at an angle. It runs when ML Kit finds nothing.
     */
    fun backup(): BarcodeReader = BarcodeReader(
        BarcodeReader.Options().apply {
            formats = setOf(
                BarcodeReader.Format.QR_CODE, BarcodeReader.Format.EAN_13, BarcodeReader.Format.EAN_8,
                BarcodeReader.Format.UPC_A, BarcodeReader.Format.UPC_E, BarcodeReader.Format.CODE_128,
                BarcodeReader.Format.CODE_39, BarcodeReader.Format.CODE_93, BarcodeReader.Format.ITF,
                BarcodeReader.Format.CODABAR, BarcodeReader.Format.DATA_MATRIX, BarcodeReader.Format.PDF_417,
                BarcodeReader.Format.AZTEC,
            )
            tryHarder = true
            tryRotate = true
            tryInvert = true
            // The text as encoded, like ML Kit's rawValue (not the "(01)…" GS1 form).
            textMode = BarcodeReader.TextMode.PLAIN
        },
    )

    private fun format(format: BarcodeReader.Format): CodeFormat {
        val name = format.name
        return when {
            name.startsWith("QR_CODE") -> CodeFormat.QR
            name.startsWith("ITF") -> CodeFormat.ITF
            name.startsWith("CODE_39") -> CodeFormat.CODE_39
            name.endsWith("PDF_417") -> CodeFormat.PDF417
            name.startsWith("AZTEC") -> CodeFormat.AZTEC
            name == "ISBN" -> CodeFormat.EAN_13
            else -> CodeFormat.fromName(name)
        }
    }

    /** What [backup] found. [width] and [height] are those of the upright picture. */
    fun fromBackup(results: List<BarcodeReader.Result>, width: Int, height: Int): List<Detected> =
        results.mapNotNull { code ->
            val value = code.text?.takeIf { it.isNotEmpty() }
                ?: code.bytes?.takeIf { it.isNotEmpty() }?.toString(Charsets.ISO_8859_1)
                ?: return@mapNotNull null
            val corners = code.position.let { listOf(it.topLeft, it.topRight, it.bottomRight, it.bottomLeft) }
            val dx = corners.sumOf { it.x }.toFloat() / 4 - width / 2f
            val dy = corners.sumOf { it.y }.toFloat() / 4 - height / 2f
            Detected(format(code.format), value, dx * dx + dy * dy)
        }

    /**
     * With a [maxZoom] above 1, ML Kit calls [onZoom] with the zoom it wants when a code is too
     * small or far away to read. [onZoom] returns whether the zoom was applied.
     */
    fun scanner(maxZoom: Float = 1f, onZoom: ((Float) -> Boolean)? = null): BarcodeScanner {
        val all = formats.keys.toIntArray()
        val options = BarcodeScannerOptions.Builder().setBarcodeFormats(all[0], *all.copyOfRange(1, all.size))
        if (onZoom != null && maxZoom > 1f) {
            options.setZoomSuggestionOptions(
                ZoomSuggestionOptions.Builder { onZoom(it) }.setMaxSupportedZoomRatio(maxZoom).build(),
            )
        }
        return BarcodeScanning.getClient(options.build())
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

    /** All codes in a picture the user chose. */
    fun scanPicture(context: Context, uri: Uri): List<Detected> {
        val bitmap = onWhite(load(context, uri))
        val scanner = scanner()
        val found = try {
            scan(scanner, InputImage.fromBitmap(bitmap, 0), bitmap.width, bitmap.height)
        } finally {
            scanner.close()
        }
        // Both readers, as a picture may hold codes only one of them can read.
        val more = fromBackup(backup().read(bitmap, Rect(0, 0, bitmap.width, bitmap.height), 0), bitmap.width, bitmap.height)
        return (found + more).distinctBy { it.key }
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
    private fun onWhite(source: Bitmap): Bitmap {
        val result = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        Canvas(result).apply {
            drawColor(Color.WHITE)
            drawBitmap(source, 0f, 0f, null)
        }
        return result
    }
}
