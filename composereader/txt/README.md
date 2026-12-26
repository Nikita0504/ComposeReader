# TXT

`TxtOpener` принимает источник с именем на `.txt` без учёта регистра. Поддерживаются `UTF_8`, `Windows1251`, `UTF_16_LE` и `UTF_16_BE`. Передавайте кодировку явно. По умолчанию используется UTF-8. Если в начале текста есть BOM, он снимается после декодирования в выбранной кодировке.

```kotlin
import com.dev.composereader.core.model.Book
import com.dev.composereader.core.model.BookSource
import com.dev.composereader.text.txt.TxtEncoding
import com.dev.composereader.text.txt.TxtOpener
import okio.Path

suspend fun openWindowsText(path: Path): Book =
    TxtOpener(encoding = TxtEncoding.Windows1251, sectionSizeBytes = 4096)
        .open(BookSource.FileSource(path))
```

## Индексация и секции

При открытии опенер проходит файл один раз и записывает смещения и длины секций. Число `sectionSizeBytes` задаёт целевой размер, по умолчанию 4096 байт. После достижения размера индексатор ждёт окончания строки с LF или CRLF. UTF-16 обрабатывается по двухбайтовым кодовым единицам. Длинная строка или файл только с CR могут образовать секцию крупнее заданного размера.

При запросе секции открывается новый поток или дескриптор, читается соответствующий диапазон и закрывается. После декодирования строки обрезаются по краям, пустые строки пропускаются, остальные становятся абзацами. Таблица содержания пуста. Пустой файл даёт одну пустую секцию.

Для источников с `openSeekable()` чтение начинается по нужному адресу. Обычный `BookSource` также подходит. Каждый переход в этом режиме заново открывает поток и пропускает байты до секции, что заметно на больших или удалённых файлах. Открытая книга предполагает неизменный набор байтов. Сохраняйте `encoding` и `sectionSizeBytes` вместе с позицией пользователя, поскольку их изменение влияет на индексы.

## Свой источник с произвольным доступом

Пример адаптера для хранилища, которое отдаёт последовательный поток и умеет читать диапазоны из одной зафиксированной версии файла. `readRange` возвращает до `length` байт. При конце файла возвращается пустой массив. Если хранилище выделяет отдельный ресурс на курсор, открывайте его внутри `openSeekable()` и освобождайте в `close()`.

```kotlin
import com.dev.composereader.core.model.SeekableBookSource
import com.dev.composereader.core.model.SeekableSource
import okio.Source

class RangeTextSource(
    override val name: String,
    override val size: Long,
    private val openStream: () -> Source,
    private val readRange: (offset: Long, length: Int) -> ByteArray,
) : SeekableBookSource {
    init {
        require(size >= 0)
    }

    override fun open(): Source = openStream()

    override fun openSeekable(): SeekableSource = object : SeekableSource {
        override val size = this@RangeTextSource.size

        override fun read(offset: Long, length: Int): ByteArray {
            require(offset >= 0 && length >= 0)
            if (offset >= size || length == 0) return ByteArray(0)
            val requested = minOf(length.toLong(), size - offset).toInt()
            return readRange(offset, requested)
        }

        override fun close() = Unit
    }
}
```

В Kotlin-проекте можно также просто передать `FileSource`. Android-пример чтения диапазонов через файловый дескриптор можно посмотреть в [DocumentBookSource.kt](../../sample/src/main/kotlin/com/dev/composereader/sample/data/DocumentBookSource.kt).

[К руководству по интеграции](../README.md)
