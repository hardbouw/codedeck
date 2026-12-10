package za.co.hbit.codedeck.parse

import java.text.Normalizer

/**
 * RFC 3492 punycode for host names. Used instead of java.net.IDN because that follows the old
 * IDNA 2003 rules, which turn some letters (ß, ς) into different names than browsers use.
 */
object Punycode {
    private const val BASE = 36
    private const val T_MIN = 1
    private const val T_MAX = 26
    private const val SKEW = 38
    private const val DAMP = 700
    private const val INITIAL_BIAS = 72
    private const val INITIAL_N = 128

    private val DOTS = Regex("[.。．｡]")

    fun hostToAscii(host: String): String = host.split(DOTS).joinToString(".") { label ->
        val mapped = Normalizer.normalize(label, Normalizer.Form.NFKC).lowercase()
        if (mapped.all { it.code < 128 }) mapped else "xn--" + encode(mapped)
    }

    /**
     * A label is only shown decoded when it is real punycode: it must decode to something
     * non-ASCII that encodes back to the same label. `xn--google-` would otherwise read "google".
     */
    fun hostToUnicode(host: String): String = host.split('.').joinToString(".") { label ->
        if (!label.startsWith("xn--", ignoreCase = true)) return@joinToString label
        val code = label.substring(4)
        val decoded = decode(code)
        val valid = decoded != null && decoded.any { it.code >= 128 } &&
            runCatching { encode(decoded) }.getOrNull().equals(code, ignoreCase = true)
        if (valid) decoded!! else label
    }

    private fun adapt(delta: Int, points: Int, first: Boolean): Int {
        var d = if (first) delta / DAMP else delta / 2
        d += d / points
        var k = 0
        while (d > ((BASE - T_MIN) * T_MAX) / 2) {
            d /= BASE - T_MIN
            k += BASE
        }
        return k + (BASE - T_MIN + 1) * d / (d + SKEW)
    }

    private fun digit(d: Int): Char = if (d < 26) 'a' + d else '0' + (d - 26)

    fun encode(label: String): String {
        val input = label.codePoints().toArray()
        val out = StringBuilder()
        input.filter { it < 128 }.forEach { out.append(it.toChar()) }
        val basic = out.length
        var handled = basic
        if (basic > 0) out.append('-')
        var n = INITIAL_N
        var delta = 0
        var bias = INITIAL_BIAS
        while (handled < input.size) {
            val m = input.filter { it >= n }.min()
            delta += (m - n) * (handled + 1)
            n = m
            for (c in input) {
                if (c < n) delta++
                if (c == n) {
                    var q = delta
                    var k = BASE
                    while (true) {
                        val t = (k - bias).coerceIn(T_MIN, T_MAX)
                        if (q < t) break
                        out.append(digit(t + (q - t) % (BASE - t)))
                        q = (q - t) / (BASE - t)
                        k += BASE
                    }
                    out.append(digit(q))
                    bias = adapt(delta, handled + 1, handled == basic)
                    delta = 0
                    handled++
                }
            }
            delta++
            n++
        }
        return out.toString()
    }

    /** Null when [text] is not valid punycode. */
    fun decode(text: String): String? = try {
        decodeOrThrow(text)
    } catch (_: RuntimeException) {
        null
    }

    private fun decodeOrThrow(text: String): String? {
        val output = mutableListOf<Int>()
        val dash = text.lastIndexOf('-')
        if (dash > 0) text.substring(0, dash).forEach { if (it.code >= 128) return null else output.add(it.code) }
        var position = if (dash > 0) dash + 1 else 0
        var n = INITIAL_N
        var i = 0
        var bias = INITIAL_BIAS
        while (position < text.length) {
            val oldI = i
            var weight = 1
            var k = BASE
            while (true) {
                if (position >= text.length) return null
                val c = text[position++]
                val d = when (c) {
                    in 'a'..'z' -> c - 'a'
                    in 'A'..'Z' -> c - 'A'
                    in '0'..'9' -> c - '0' + 26
                    else -> return null
                }
                if (d > (Int.MAX_VALUE - i) / weight) return null
                i += d * weight
                val t = (k - bias).coerceIn(T_MIN, T_MAX)
                if (d < t) break
                if (weight > Int.MAX_VALUE / (BASE - t)) return null
                weight *= BASE - t
                k += BASE
            }
            bias = adapt(i - oldI, output.size + 1, oldI == 0)
            val step = i / (output.size + 1)
            if (step > 0x10FFFF - n) return null
            n += step
            i %= output.size + 1
            if (n in 0xD800..0xDFFF) return null
            output.add(i++, n)
        }
        return String(output.toIntArray(), 0, output.size)
    }
}
