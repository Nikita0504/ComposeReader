# core-model

Модель книги и контракты для собственного источника или формата. Модуль использует Kotlin и Okio. Android и Compose нужны только тому коду, который работает с платформой или отображает книгу.

| Тип | Что описывает |
|---|---|
| `BookSource` | Имя и новый последовательный поток `okio.Source` при каждом `open()`. |
| `SeekableBookSource` | Источник с размером в байтах и независимым `SeekableSource` для чтения диапазонов. |
| `BookOpener` | Проверку `canOpen(source)` и приостанавливаемое открытие `open(source)`. |
| `Book` | Метаданные, оглавление, число секций, ленивую загрузку блоков и ресурсов, закрытие. |
| `TextBook` | Готовый `Book` с функциями `sectionLoader`, `resourceLoader` и `onClose`. |
| `TextBlock` | Абзац с диапазонами `TextSpan`, заголовок или ссылка на изображение. |

`TextSpan.start` включён в диапазон, `end` исключён. Смещения соответствуют индексам Kotlin `String`. Поддерживаемые типы — `Bold`, `Italic`, `Strikethrough` и `Link`. Для изображения `ref` передаётся в `Book.loadResource`. Метод по умолчанию возвращает `null`, поэтому собственный `Book` с одним текстом может его не переопределять.

## Свой источник

Используйте `BookSource.FileSource` для локального пути Okio и `BookSource.BytesSource` для небольшого содержимого, которое уже находится в памяти. Для хранилища приложения передайте функцию, которая каждый раз создаёт новый поток.

```kotlin
import com.dev.composereader.core.model.BookSource
import okio.Source

class ReopenableBookSource(
    override val name: String,
    private val openStream: () -> Source,
) : BookSource {
    override fun open(): Source = openStream()
}
```

`ReopenableBookSource("manual.txt", store::openManual)` можно передать в `TxtOpener`, если `store.openManual()` возвращает независимый поток с начала документа. При использовании готовых TXT и FB2 опенеров имя должно содержать соответствующее расширение. Поток закрывает потребитель, поэтому передавайте фабрику потока. Для больших TXT реализуйте [произвольный доступ](../txt/README.md#свой-источник-с-произвольным-доступом).

## Свой opener

В примере приложение уже умеет отдавать список заголовков и читать одну главу по индексу. Opener использует заголовки для оглавления и обращается за текстом только при загрузке секции. Пустая глава допустима, а пустая коллекция даёт книгу без секций.

```kotlin
import com.dev.composereader.core.model.Book
import com.dev.composereader.core.model.BookMetadata
import com.dev.composereader.core.model.BookOpener
import com.dev.composereader.core.model.BookSource
import com.dev.composereader.core.model.Locator
import com.dev.composereader.core.model.TextBlock
import com.dev.composereader.core.model.TextBook
import com.dev.composereader.core.model.TocEntry

interface ChapterSource : BookSource {
    val chapterTitles: List<String>
    suspend fun readChapter(index: Int): List<String>
}

class ChapterOpener : BookOpener {
    override fun canOpen(source: BookSource): Boolean = source is ChapterSource

    override suspend fun open(source: BookSource): Book {
        require(source is ChapterSource)
        val titles = source.chapterTitles.toList()
        return TextBook(
            metadata = BookMetadata(title = source.name),
            toc = titles.mapIndexed { index, title -> TocEntry(title, Locator(index)) },
            sectionCount = titles.size,
            sectionLoader = { index ->
                listOf(TextBlock.Heading(1, titles[index])) +
                    source.readChapter(index).map { TextBlock.Paragraph(it) }
            },
        )
    }
}
```

Зарегистрируйте `ChapterOpener()` вместе с `TextBookRenderer()`. Конкретный `ChapterSource` реализует обычный `BookSource.open()` для байтового представления документа, а этот опенер читает главы через `readChapter`. Сохраняйте порядок глав и переключайте блокирующий ввод-вывод на `Dispatchers.IO`. Для байтового формата opener может создать индекс в `open` и использовать смещения в `sectionLoader`. Закрывайте потоки через `use`, проверяйте отмену при длительном чтении и освобождайте ресурсы сессии через `onClose`.

Используйте собственный тип `Book`, когда модель контента отличается от `TextBook`. Индексы секций идут от `0` до `sectionCount - 1` и стабильны в открытой книге. Дайте своему типу [подходящий рендерер](../compose/README.md#свой-рендерер), если его нужно показать в Compose.

## Позиция и текстовые якоря

**`Locator`** хранит позицию чтения. `offset` — индекс в UTF-16 внутри текста секции. Заголовки и абзацы учитываются подряд без разделителей, изображения добавляют ноль. `progress` — необязательная оценка в диапазоне от 0 до 1. Стабильность `sectionIndex` зависит от версии источника и нарезки. Если раньше приложение сохраняло пиксельные смещения, для старых записей сохраните `sectionIndex` и сбросьте `offset` в `0`.

**`TextAnchor`** адресует диапазон в одном `Paragraph` или `Heading`. Он хранит индекс секции, индекс блока, границы `[start, end)`, цитату `selectedText` и опциональный контекст из того же блока. `TextSelection` объединяет упорядоченные якоря с одним якорем на блок. Её `selectedText` соединяет цитаты переводами строк.

**`TextAnchorResolver`** сначала проверяет исходную позицию, затем ищет цитату и сравнивает контекст. Используйте `resolveInBlock`, если текст блока уже известен, `resolveInSection`, если известна секция, или `resolveInBook` для поиска в соседних секциях. По умолчанию поиск по книге ограничен расстоянием в одну секцию от исходного индекса. При неоднозначном результате возвращается `null`. Оставьте такую аннотацию в хранилище и показывайте подсветку после успешного восстановления.

[К руководству по интеграции](../README.md)
