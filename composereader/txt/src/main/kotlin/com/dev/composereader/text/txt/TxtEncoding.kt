package com.dev.composereader.text.txt

/**
 * Supported byte encodings for plain text books.
 *
 * UTF-16 is intentionally not supported.
 */
public enum class TxtEncoding {
    /** UTF-8, with or without a leading byte-order mark. */
    UTF_8,

    /** Single-byte Windows-1251. */
    Windows1251,
}
