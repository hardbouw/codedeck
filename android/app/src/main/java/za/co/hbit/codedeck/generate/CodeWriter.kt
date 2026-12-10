package za.co.hbit.codedeck.generate

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.WriterException
import com.google.zxing.oned.Code128Writer
import com.google.zxing.oned.EAN13Writer
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder
import za.co.hbit.codedeck.parse.Ean

enum class GenerateError { EMPTY, NOT_ASCII, TOO_LONG, EAN_DIGITS, EAN_CHECK, WIFI_PASSWORD }

class GenerateException(val error: GenerateError) : Exception(error.name)

/**
 * A code as a grid of modules, quiet zone included. A 1D code has a height of one module and is
 * stretched when drawn.
 */
class Symbol(val width: Int, val height: Int, private val dark: BooleanArray, val caption: String?) {
    fun isDark(x: Int, y: Int): Boolean = dark[y * width + x]
    val isLinear: Boolean get() = height == 1

    /** Whole pixels per module, so edges stay sharp, giving an image at least [MIN_PIXELS] wide. */
    val scale: Int get() = (MIN_PIXELS + width - 1) / width

    companion object {
        const val MIN_PIXELS = 1024
    }
}

object CodeWriter {
    private const val QR_QUIET = 4
    private const val LINEAR_QUIET = 11
    private const val CODE_128_MAX = 80

    fun qr(text: String): Symbol {
        if (text.isEmpty()) throw GenerateException(GenerateError.EMPTY)
        // Plain ASCII needs no character set marker; anything else is marked as UTF-8.
        val hints = if (text.all { it.code < 128 }) emptyMap() else mapOf(EncodeHintType.CHARACTER_SET to "UTF-8")
        val matrix = try {
            Encoder.encode(text, ErrorCorrectionLevel.M, hints).matrix
        } catch (_: WriterException) {
            throw GenerateException(GenerateError.TOO_LONG)
        }
        val size = matrix.width + 2 * QR_QUIET
        val dark = BooleanArray(size * size)
        for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
            dark[(y + QR_QUIET) * size + x + QR_QUIET] = matrix.get(x, y).toInt() == 1
        }
        return Symbol(size, size, dark, null)
    }

    fun code128(text: String): Symbol {
        if (text.isEmpty()) throw GenerateException(GenerateError.EMPTY)
        if (text.any { it.code > 127 }) throw GenerateException(GenerateError.NOT_ASCII)
        if (text.length > CODE_128_MAX) throw GenerateException(GenerateError.TOO_LONG)
        val matrix = Code128Writer().encode(text, BarcodeFormat.CODE_128, 0, 1, mapOf(EncodeHintType.MARGIN to 0))
        return linear(BooleanArray(matrix.width) { matrix.get(it, 0) }, text)
    }

    /** Takes 12 digits (the check digit is added) or 13 (the check digit is verified). */
    fun ean13Digits(input: String): String {
        val digits = input.filterNot { it == ' ' || it == '-' }
        if (digits.isEmpty()) throw GenerateException(GenerateError.EMPTY)
        if (digits.length !in 12..13 || digits.any { it !in '0'..'9' }) throw GenerateException(GenerateError.EAN_DIGITS)
        val full = digits.take(12) + Ean.checkDigit(digits.take(12))
        if (digits.length == 13 && digits != full) throw GenerateException(GenerateError.EAN_CHECK)
        return full
    }

    fun ean13(input: String): Symbol {
        val digits = ean13Digits(input)
        val matrix = EAN13Writer().encode(digits, BarcodeFormat.EAN_13, 0, 1, mapOf(EncodeHintType.MARGIN to 0))
        return linear(BooleanArray(matrix.width) { matrix.get(it, 0) }, digits)
    }

    private fun linear(bars: BooleanArray, caption: String): Symbol {
        val width = bars.size + 2 * LINEAR_QUIET
        val dark = BooleanArray(width)
        bars.copyInto(dark, LINEAR_QUIET)
        return Symbol(width, 1, dark, caption)
    }
}
