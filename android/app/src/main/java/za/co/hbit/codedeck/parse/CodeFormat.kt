package za.co.hbit.codedeck.parse

/** The symbologies the app reads. [label] is the technical name, the same in every language. */
enum class CodeFormat(val label: String) {
    QR("QR Code"),
    EAN_13("EAN-13"),
    EAN_8("EAN-8"),
    UPC_A("UPC-A"),
    UPC_E("UPC-E"),
    CODE_128("Code 128"),
    CODE_39("Code 39"),
    CODE_93("Code 93"),
    ITF("ITF"),
    CODABAR("Codabar"),
    DATA_MATRIX("Data Matrix"),
    PDF417("PDF417"),
    AZTEC("Aztec"),
    UNKNOWN("Unknown");

    val isProduct: Boolean get() = this == EAN_13 || this == EAN_8 || this == UPC_A || this == UPC_E

    companion object {
        fun fromName(name: String?): CodeFormat = entries.firstOrNull { it.name == name } ?: UNKNOWN
    }
}
