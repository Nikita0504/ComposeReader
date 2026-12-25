package com.dev.composereader.text.txt

/**
 * Decodes [bytes] using [encoding].
 *
 * UTF-16 decoding combines valid surrogate pairs, replaces unpaired surrogates with
 * `U+FFFD`, and replaces an odd trailing byte with `U+FFFD`.
 */
internal fun decodeTxt(bytes: ByteArray, encoding: TxtEncoding): String = when (encoding) {
    TxtEncoding.UTF_8 -> bytes.decodeToString(throwOnInvalidSequence = false)
    TxtEncoding.Windows1251 -> decodeWindows1251(bytes)
    TxtEncoding.UTF_16_LE -> decodeUtf16(bytes, littleEndian = true)
    TxtEncoding.UTF_16_BE -> decodeUtf16(bytes, littleEndian = false)
}

private fun decodeWindows1251(bytes: ByteArray): String {
    val chars = CharArray(bytes.size)
    for (index in bytes.indices) {
        val byte: Int = bytes[index].toInt() and 0xFF
        chars[index] = windows1251Char(byte)
    }
    return chars.concatToString()
}

private fun windows1251Char(byte: Int): Char = when {
    byte < 0x80 -> byte.toChar()
    byte < 0xC0 -> WINDOWS_1251_HIGH[byte - 0x80]
    byte < 0xE0 -> (0x0410 + (byte - 0xC0)).toChar()
    else -> (0x0430 + (byte - 0xE0)).toChar()
}

private fun decodeUtf16(bytes: ByteArray, littleEndian: Boolean): String {
    val result = StringBuilder(bytes.size / 2)
    var index = 0
    while (index + 1 < bytes.size) {
        val unit: Int = utf16CodeUnit(bytes[index], bytes[index + 1], littleEndian)
        if (unit in 0xD800..0xDBFF) {
            if (index + 3 < bytes.size) {
                val low: Int = utf16CodeUnit(bytes[index + 2], bytes[index + 3], littleEndian)
                if (low in 0xDC00..0xDFFF) {
                    result.append(unit.toChar())
                    result.append(low.toChar())
                    index += 4
                    continue
                }
            }
            result.append('\uFFFD')
            index += 2
            continue
        }
        if (unit in 0xDC00..0xDFFF) {
            result.append('\uFFFD')
            index += 2
            continue
        }
        result.append(unit.toChar())
        index += 2
    }
    if (index < bytes.size) result.append('\uFFFD')
    return result.toString()
}

private fun utf16CodeUnit(first: Byte, second: Byte, littleEndian: Boolean): Int {
    val a: Int = first.toInt() and 0xFF
    val b: Int = second.toInt() and 0xFF
    return if (littleEndian) (b shl 8) or a else (a shl 8) or b
}

private const val WINDOWS_1251_HIGH: String =
    "\u0402\u0403\u201A\u0453\u201E\u2026\u2020\u2021\u20AC\u2030\u0409\u2039\u040A\u040C\u040B\u040F" +
        "\u0452\u2018\u2019\u201C\u201D\u2022\u2013\u2014\uFFFD\u2122\u0459\u203A\u045A\u045C\u045B\u045F" +
        "\u00A0\u040E\u045E\u0408\u00A4\u0490\u00A6\u00A7\u0401\u00A9\u0404\u00AB\u00AC\u00AD\u00AE\u0407" +
        "\u00B0\u00B1\u0406\u0456\u0491\u00B5\u00B6\u00B7\u0451\u2116\u0454\u00BB\u0458\u0405\u0455\u0457"
