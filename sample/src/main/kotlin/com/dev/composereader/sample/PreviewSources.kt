package com.dev.composereader.sample

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.dev.composereader.core.model.BookSource
import com.dev.composereader.text.fb2.Fb2CacheKey
import java.io.InputStream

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
    val size: Long,
    val lastModified: Long,
) : BookSource {
    val id: String = uri.toString()

    override fun open(): InputStream {
        return context.contentResolver.openInputStream(uri)
            ?: error("Cannot open $uri")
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
