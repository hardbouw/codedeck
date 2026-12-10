package za.co.hbit.codedeck.generate

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

/** Always black on white, whole pixels per module, whatever the app's theme. */
fun Symbol.toBitmap(): Bitmap {
    val s = scale
    val black = Paint().apply { color = Color.BLACK; isAntiAlias = false }
    if (!isLinear) {
        val w = width * s
        val pixels = IntArray(w * height * s)
        val row = IntArray(w)
        for (y in 0 until height) {
            for (x in 0 until width) row.fill(if (isDark(x, y)) Color.BLACK else Color.WHITE, x * s, (x + 1) * s)
            for (line in 0 until s) row.copyInto(pixels, (y * s + line) * w)
        }
        return Bitmap.createBitmap(pixels, w, height * s, Bitmap.Config.ARGB_8888)
    }
    val imageWidth = width * s
    val margin = imageWidth / 20
    val barHeight = imageWidth * 2 / 5
    val textSize = imageWidth / 14f
    val bitmap = Bitmap.createBitmap(imageWidth, margin + barHeight + (textSize * 1.4f).toInt() + margin, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.WHITE)
    for (x in 0 until width) {
        if (isDark(x, 0)) canvas.drawRect(x * s * 1f, margin * 1f, (x + 1) * s * 1f, (margin + barHeight) * 1f, black)
    }
    caption?.let { text ->
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
            this.textSize = textSize
        }
        val shown = text.map { if (it.code < 32 || it.code == 127) ' ' else it }.joinToString("")
        val room = imageWidth - 2f * margin
        val needed = paint.measureText(shown)
        if (needed > room) paint.textSize = textSize * room / needed
        canvas.drawText(shown, imageWidth / 2f, margin + barHeight + textSize * 1.1f, paint)
    }
    return bitmap
}

private fun Bitmap.writeTo(stream: java.io.OutputStream) {
    check(compress(Bitmap.CompressFormat.PNG, 100, stream)) { "PNG not written" }
}

/** Saves to Pictures/CodeDeck. Android 9 and older needs the storage permission first. */
fun savePng(context: Context, bitmap: Bitmap, name: String) {
    if (Build.VERSION.SDK_INT >= 29) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/CodeDeck")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = checkNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
        try {
            checkNotNull(resolver.openOutputStream(uri)).use { bitmap.writeTo(it) }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
    } else {
        @Suppress("DEPRECATION")
        val folder = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "CodeDeck")
        check(folder.isDirectory || folder.mkdirs()) { "No folder" }
        val file = File(folder, name)
        file.outputStream().use { bitmap.writeTo(it) }
        MediaScannerConnection.scanFile(context, arrayOf(file.path), arrayOf("image/png"), null)
    }
}
