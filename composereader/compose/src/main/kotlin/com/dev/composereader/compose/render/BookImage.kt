package com.dev.composereader.compose.render

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.dev.composereader.core.model.TextBook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun BookImage(book: TextBook, bookId: Int, ref: String, alt: String?) {
    val initial: ImageBitmap? = remember(bookId, ref) { BookImageCache.get(bookId = bookId, ref = ref) }
    var bitmap: ImageBitmap? by remember(bookId, ref) { mutableStateOf(initial) }

    LaunchedEffect(bookId, ref) {
        if (bitmap == null) {
            val loaded: ImageBitmap? = loadImageBitmap(book = book, ref = ref)
            if (loaded != null) BookImageCache.put(bookId = bookId, ref = ref, bitmap = loaded)
            bitmap = loaded
        }
    }

    val imageBitmap: ImageBitmap? = bitmap
    if (imageBitmap != null) {
        Image(
            bitmap = imageBitmap,
            contentDescription = alt,
            contentScale = ContentScale.FillWidth,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp),
        )
    } else {
        Text(
            text = alt ?: "[Image]",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private suspend fun loadImageBitmap(book: TextBook, ref: String): ImageBitmap? {
    val bytes: ByteArray = withContext(Dispatchers.IO) { book.loadResource(ref) } ?: return null
    return withContext(Dispatchers.Default) { decodeImageBitmap(bytes) }
}

private fun decodeImageBitmap(bytes: ByteArray): ImageBitmap? {
    if (bytes.isEmpty()) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    val srcWidth: Int = bounds.outWidth
    val srcHeight: Int = bounds.outHeight
    if (srcWidth <= 0 || srcHeight <= 0) return null

    val options = BitmapFactory.Options().apply {
        inSampleSize = calculateInSampleSize(srcWidth = srcWidth, srcHeight = srcHeight, maxSize = 2048)
    }
    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null
    return bitmap.asImageBitmap()
}

private fun calculateInSampleSize(srcWidth: Int, srcHeight: Int, maxSize: Int): Int {
    var sample: Int = 1
    var width: Int = srcWidth
    var height: Int = srcHeight
    while (width / 2 > maxSize || height / 2 > maxSize) {
        sample *= 2
        width /= 2
        height /= 2
    }
    return sample
}
