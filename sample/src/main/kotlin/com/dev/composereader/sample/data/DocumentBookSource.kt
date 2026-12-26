package com.dev.composereader.sample.data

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
import java.io.IOException
import okio.Source
import okio.source

internal fun documentSource(context: Context, uri: Uri): DocumentBookSource {
    val resolver = context.contentResolver
    var name = uri.lastPathSegment
    var size = 0L
    var updated = 0L
    resolver.query(uri, null, null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let {
                name = cursor.getString(it) ?: name
            }
            cursor.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 }?.let {
                size = cursor.getLong(it)
            }
            val modified = cursor.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_LAST_MODIFIED)
            val mediaModified = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
            updated = when {
                modified >= 0 && !cursor.isNull(modified) -> cursor.getLong(modified)
                mediaModified >= 0 && !cursor.isNull(mediaModified) -> cursor.getLong(mediaModified) * 1000L
                else -> 0L
            }
        }
    }
    val source = DocumentBookSource(context, uri, name, size, updated)
    // Providers can return a pipe instead of a regular file.
    val seekableSize = try {
        resolver.openFileDescriptor(uri, "r")?.use { descriptor ->
            Os.lseek(descriptor.fileDescriptor, 0, OsConstants.SEEK_CUR)
            descriptor.statSize.takeIf { it >= 0 }
        }
    } catch (_: ErrnoException) {
        null
    } catch (_: IOException) {
        null
    }
    return if (seekableSize != null) DocumentBookSource.Seekable(source, seekableSize) else source
}

internal open class DocumentBookSource(
    protected val context: Context,
    protected val uri: Uri,
    override val name: String?,
    val reportedSize: Long,
    val lastModified: Long,
) : BookSource {
    val id: String get() = uri.toString()

    override fun open(): Source =
        context.contentResolver.openInputStream(uri)?.source() ?: throw IOException("Cannot read document")

    private class DescriptorSource(
        private val descriptor: ParcelFileDescriptor,
        override val size: Long,
    ) : SeekableSource {
        override fun read(offset: Long, length: Int): ByteArray {
            require(offset >= 0 && length >= 0)
            val count = minOf(length.toLong(), (size - offset).coerceAtLeast(0)).toInt()
            val bytes = ByteArray(count)
            var read = 0
            while (read < count) {
                val next = Os.pread(descriptor.fileDescriptor, bytes, read, count - read, offset + read)
                if (next <= 0) break
                read += next
            }
            return if (read == count) bytes else bytes.copyOf(read)
        }

        override fun close() = descriptor.close()
    }

    protected fun openDescriptor(size: Long): SeekableSource {
        val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
            ?: throw IOException("Cannot open document")
        return DescriptorSource(descriptor, size)
    }

    class Seekable(source: DocumentBookSource, override val size: Long) :
        DocumentBookSource(source.context, source.uri, source.name, size, source.lastModified),
        SeekableBookSource {
        override fun openSeekable(): SeekableSource = openDescriptor(size)
    }
}

internal fun cacheKeyOf(source: BookSource): Fb2CacheKey = when (source) {
    is DocumentBookSource -> Fb2CacheKey(source.id, source.reportedSize, source.lastModified)
    is BookSource.BytesSource -> Fb2CacheKey(checkNotNull(source.name), source.size, 0L)
    else -> error("The sample cache only accepts demo or document sources")
}
