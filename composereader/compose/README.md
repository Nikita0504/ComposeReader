# Compose

`ReaderHost` подбирает подходящий `BookRenderer` из `ReaderRegistry` и привязывает `ReaderState` к книге. Встроенный `TextBookRenderer` работает с `TextBook`. Он рисует секции через `LazyColumn`, загружает соседние секции заранее и отображает переданные подсветки. Рабочий пример подключения есть в [общем руководстве](../README.md#открытие-и-отображение-книги).

## Позиция и навигация

Передайте сохранённую позицию в `rememberReaderState(initialLocator)` или вызовите `goTo(locator)` после привязки хоста к книге. `goToSection(index)` переносит к началу секции, `nextSection()` и `previousSection()` возвращают `false` на границе книги. Для оглавления используйте `book.toc` и `TocEntry.locator`. Проверяйте, входит ли сохранённый индекс в `0 until book.sectionCount`, прежде чем передавать его в навигацию.

`ReaderState.locator` — наблюдаемое состояние Compose. Ниже эффект передаёт изменения в функцию приложения. Подключайте его с тем же `bookId` и тем же состоянием, которые использует ридер.

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import com.dev.composereader.compose.state.ReaderState
import com.dev.composereader.core.model.Locator

@Composable
fun SaveReadingPosition(
    bookId: String,
    state: ReaderState,
    save: suspend (String, Locator) -> Unit,
) {
    val latestSave = rememberUpdatedState(save)
    LaunchedEffect(bookId, state) {
        snapshotFlow { state.locator }.collect { locator ->
            latestSave.value(bookId, locator)
        }
    }
}
```

`rememberReaderState` использует `ReaderState.Saver` для сохранённого состояния Compose. Для истории чтения между запусками используйте хранилище приложения. Если записываете на диск, учитывайте частоту обновлений при прокрутке. `Saver` сбрасывает смещение из старого четырёхэлементного состояния, в котором оно измерялось в пикселях.

Рендерер сохраняет начало видимой строки в текстовых координатах. Точность восстановления ограничена границами прокрутки. Прогресс учитывает положение внутри секции, а секции имеют одинаковый вес. `listState` подходит для UI, привязанного к вертикальному списку.

## Выделение и свои действия

`onSelectionChange` передаёт текущее временное `TextSelection`, включая `null` при сбросе. За действие отвечает приложение. Пустой список `selectionActions` скрывает меню, оставляя жесты выделения и `activeSelection`. Навигация и смена книги сбрасывают временное выделение.

```kotlin
import androidx.compose.runtime.Composable
import com.dev.composereader.compose.host.ReaderHost
import com.dev.composereader.compose.registry.ReaderRegistry
import com.dev.composereader.compose.render.TextHighlight
import com.dev.composereader.compose.selection.SelectionAction
import com.dev.composereader.core.model.Book
import com.dev.composereader.core.model.TextAnchor

@Composable
fun NotesReader(
    book: Book,
    registry: ReaderRegistry,
    highlights: List<TextHighlight>,
    addNote: (List<TextAnchor>) -> Unit,
) {
    ReaderHost(
        book = book,
        registry = registry,
        highlights = highlights,
        selectionActions = listOf(SelectionAction("note", "Заметка")),
        onSelectionAction = { action, selection ->
            if (action.id == "note") addNote(selection.anchors)
        },
    )
}
```

Сохраните якоря с заметкой, восстановите их при изменении книги через [`TextAnchorResolver`](../core-model/README.md#позиция-и-текстовые-якоря) и верните действительные диапазоны как `TextHighlight`. Встроенный рендерер ограничивает диапазон длиной текста. Цвет ссылки имеет приоритет над цветом текста подсветки.

## Стили и ссылки

`ReaderStyle.Light`, `Dark` и `Sepia` — исходные пресеты. Через `copy` задайте шрифт, высоту строки, расстояние между блоками, отступы, цвет выделения и оформление его меню. Некоторые значения по умолчанию берутся из `MaterialTheme`, в том числе базовая типографика заголовков. Цвет ссылок задаётся встроенным рендерером.

```kotlin
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dev.composereader.compose.render.TextBookRenderer
import com.dev.composereader.compose.style.ReaderStyle

val readingStyle = ReaderStyle.Sepia.copy(
    fontSize = 20.sp,
    lineHeight = 32.sp,
    paragraphSpacing = 10.dp,
)

fun textRenderer(showNote: (String) -> Unit): TextBookRenderer =
    TextBookRenderer(onLinkClick = { ref ->
        if (ref.startsWith("#")) showNote(ref.removePrefix("#"))
    })
```

HTTP(S)-ссылки отображаются как `LinkAnnotation.Url`. Обработчик `onLinkClick` предназначен для целей вроде `#note1`. Метод `showNote` в примере — функция приложения, которая знает, где взять содержимое сноски.

## Свой рендерер

Если нужно добавить UI вокруг текста, используйте делегирование. Ниже рендерер добавляет заголовок книги и передаёт тому же `TextBookRenderer` все параметры, включая меню и подсветки.

```kotlin
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.dev.composereader.compose.registry.ReaderRegistry
import com.dev.composereader.compose.render.BookRenderer
import com.dev.composereader.compose.render.TextBookRenderer
import com.dev.composereader.compose.render.TextHighlight
import com.dev.composereader.compose.selection.SelectionAction
import com.dev.composereader.compose.state.ReaderState
import com.dev.composereader.compose.style.ReaderStyle
import com.dev.composereader.core.model.Book
import com.dev.composereader.core.model.TextBook
import com.dev.composereader.core.model.TextSelection

class TitledTextRenderer(
    private val textRenderer: TextBookRenderer = TextBookRenderer(),
) : BookRenderer<TextBook> {
    override fun supports(book: Book): Boolean = book is TextBook

    @Composable
    override fun Render(
        book: TextBook,
        state: ReaderState,
        style: ReaderStyle,
        modifier: Modifier,
        highlights: List<TextHighlight>,
        selectionActions: List<SelectionAction>,
        onSelectionAction: ((SelectionAction, TextSelection) -> Unit)?,
    ) {
        Column(modifier) {
            book.metadata.title?.let { Text(it) }
            textRenderer.Render(
                book = book,
                state = state,
                style = style,
                modifier = Modifier.fillMaxWidth().weight(1f),
                highlights = highlights,
                selectionActions = selectionActions,
                onSelectionAction = onSelectionAction,
            )
        }
    }
}

val customRenderers = ReaderRegistry(renderers = listOf(TitledTextRenderer()))
```

При наличии нескольких рендереров для одного типа поставьте специализированный первым. `supports` должен проверять именно тот тип, который принимает `Render`. Для рендерера собственного `Book` реализуйте ленивую загрузку и прокрутку, а позицию передавайте через `state.updateLocator`. Поведение `goTo` внутри секции, жесты выделения и подсветки встроены в текстовый рендерер. При полной замене рендерера подключите нужные функции отдельно и определите, какие действия поддерживает ваш интерфейс.

[К руководству по интеграции](../README.md)
