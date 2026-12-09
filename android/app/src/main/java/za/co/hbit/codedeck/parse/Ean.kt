package za.co.hbit.codedeck.parse

object Ean {
    /** The check digit for the first 12 digits of an EAN-13. */
    fun checkDigit(first12: String): Int {
        require(first12.length == 12 && first12.all { it in '0'..'9' })
        val sum = first12.mapIndexed { i, c -> (c - '0') * if (i % 2 == 0) 1 else 3 }.sum()
        return (10 - sum % 10) % 10
    }
}
