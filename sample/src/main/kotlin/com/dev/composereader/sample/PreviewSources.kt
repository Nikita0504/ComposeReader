package com.dev.composereader.sample

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import com.dev.composereader.core.model.BookSource
import com.dev.composereader.core.model.SeekableBookSource
import com.dev.composereader.core.model.SeekableSource
import com.dev.composereader.text.fb2.Fb2CacheKey
import okio.Source
import okio.source

internal enum class DemoFormat {
    Txt,
    Fb2,
}

internal fun currentSource(
    context: Context,
    format: DemoFormat,
    uri: Uri?,
): BookSource {
    if (uri != null) {
        val columns = context.contentResolver.query(uri, null, null, null, null)
        val info = columns?.use { cursor ->
            if (!cursor.moveToFirst()) {
                null
            } else {
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                val modifiedIndex = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                val size = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else 0L
                val modified = if (modifiedIndex >= 0 && !cursor.isNull(modifiedIndex)) cursor.getLong(modifiedIndex) else 0L
                size to modified
            }
        }
        return UriBookSource(
            context = context,
            uri = uri,
            name = uri.displayName(context),
            size = info?.first ?: 0L,
            lastModified = info?.second ?: 0L,
        )
    }

    return when (format) {
        DemoFormat.Txt -> BookSource.BytesSource(
            name = "demo.txt",
            bytes = demoText.toByteArray(),
        )

        DemoFormat.Fb2 -> BookSource.BytesSource(
            name = "demo.fb2",
            bytes = demoFb2.toByteArray(),
        )
    }
}

internal fun formatFromName(name: String?): DemoFormat {
    return if (name?.endsWith(".fb2", ignoreCase = true) == true) {
        DemoFormat.Fb2
    } else {
        DemoFormat.Txt
    }
}

private class UriBookSource(
    private val context: Context,
    private val uri: Uri,
    override val name: String?,
    override val size: Long,
    val lastModified: Long,
) : SeekableBookSource {
    val id: String = uri.toString()

    override fun open(): Source {
        return context.contentResolver.openInputStream(uri)?.source()
            ?: error("Cannot open $uri")
    }

    override fun openSeekable(): SeekableSource {
        val descriptor: ParcelFileDescriptor = context.contentResolver.openFileDescriptor(uri, "r")
            ?: error("Cannot open $uri")
        val total: Long = try {
            Os.lseek(descriptor.fileDescriptor, 0L, OsConstants.SEEK_CUR)
            Os.fstat(descriptor.fileDescriptor).st_size
        } catch (error: ErrnoException) {
            descriptor.close()
            throw error
        }
        return object : SeekableSource {
            override val size: Long = total

            override fun read(offset: Long, length: Int): ByteArray {
                require(offset >= 0L) { "offset must be non-negative" }
                require(length >= 0) { "length must be non-negative" }
                if (length == 0 || offset >= total) return ByteArray(0)
                val wanted: Int = minOf(length.toLong(), total - offset).toInt()
                val bytes = ByteArray(wanted)
                var filled = 0
                while (filled < wanted) {
                    val read: Int = Os.pread(
                        descriptor.fileDescriptor,
                        bytes,
                        filled,
                        wanted - filled,
                        offset + filled.toLong(),
                    )
                    if (read <= 0) break
                    filled += read
                }
                return bytes.copyOf(filled)
            }

            override fun close() {
                descriptor.close()
            }
        }
    }
}

internal fun cacheKeyOf(source: BookSource): Fb2CacheKey = when (source) {
    is UriBookSource -> Fb2CacheKey(source.id, source.size, source.lastModified)
    is BookSource.BytesSource -> Fb2CacheKey(source.name ?: "memory", source.bytes.size.toLong(), 0L)
    else -> Fb2CacheKey(source.name ?: "unknown", 0L, 0L)
}

internal fun Uri.displayName(context: Context): String? {
    val cursor = context.contentResolver.query(this, null, null, null, null)
    cursor?.use {
        val index = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (index >= 0 && it.moveToFirst()) {
            return it.getString(index)
        }
    }
    return lastPathSegment
}
