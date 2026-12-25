package com.dev.composereader.text.txt

/**
 * Supported byte encodings for plain text books.
 *
 * The caller selects the encoding explicitly; the library does not sniff byte-order marks
 * or guess UTF-16 endianness. A leading UTF-16 byte-order mark is decoded to `U+FEFF` and
 * stripped from the first section by [TxtOpener].
 */
public enum class TxtEncoding {
    /** UTF-8, with or without a leading byte-order mark. */
    UTF_8,

    /** Single-byte Windows-1251. */
    Windows1251,

    /** UTF-16 little-endian (two-byte code units, optional `FF FE` byte-order mark). */
    UTF_16_LE,

    /** UTF-16 big-endian (two-byte code units, optional `FE FF` byte-order mark). */
    UTF_16_BE,
}
