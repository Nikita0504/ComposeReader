# Интеграция ComposeReader

`BookSource` описывает, откуда читать байты. `BookOpener` превращает их в `Book` с индексом секций. `ReaderHost` выбирает `BookRenderer` из явного реестра. Эти три части можно заменять независимо.

| Модуль | Что подключать |
|---|---|
| [core-model](core-model/README.md) | Контракты, модель текста и координаты. Достаточно для собственного парсера. |
| [txt](txt/README.md) | Чтение TXT с выбранной кодировкой. |
| [fb2](fb2/README.md) | Чтение FB2, метаданные, оглавление, изображения и дисковый кеш секций. |
| [compose](compose/README.md) | Готовый ридер, навигация, выделение и настройка оформления. |

## Подключение

Модулю `compose` нужно Android-приложение с включённым Compose, `compileSdk 37` или выше и `minSdk 24` или выше. Модули модели и парсеров собираются для JVM 11. Они подходят и для кода, который работает без Android UI.

Из корня репозитория выполните `./gradlew publishToMavenLocal`. Добавьте `mavenLocal()` в репозитории проекта-потребителя, где объявлены `google()` и `mavenCentral()`. Затем добавьте нужные артефакты.

```kotlin
dependencies {
    implementation("com.dev.composereader:compose:1.0.0-SNAPSHOT")
    implementation("com.dev.composereader:txt:1.0.0-SNAPSHOT")
    implementation("com.dev.composereader:fb2:1.0.0-SNAPSHOT")
}
```

`core-model` приходит транзитивно. `compose` экспортирует Compose BOM в конфигурацию компиляции. Для Kotlin/JVM-проекта без UI подключите `core-model` и нужный парсер. Настройки артефактов и публикации описаны в [руководстве для мейнтейнеров](PUBLISHING.md).

### Подключение через JitPack

После появления сборки на JitPack добавьте его в блок репозиториев Gradle рядом с `google()` и `mavenCentral()`.

```kotlin
maven("https://jitpack.io") {
    content { includeGroup("com.github.Nikita0504.ComposeReader") }
}
```

Для репозитория `Nikita0504/ComposeReader` зависимости будут выглядеть так. Подставьте существующий тег или SHA коммита вместо `TAG_OR_COMMIT`.

```kotlin
dependencies {
    implementation("com.github.Nikita0504.ComposeReader:compose:TAG_OR_COMMIT")
    implementation("com.github.Nikita0504.ComposeReader:txt:TAG_OR_COMMIT")
    implementation("com.github.Nikita0504.ComposeReader:fb2:TAG_OR_COMMIT")
}
```

## Открытие и отображение книги

Создайте реестр там, где приложение собирает зависимости. Реестр выбирает **первый подходящий** opener или renderer в порядке регистрации.

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import com.dev.composereader.compose.host.ReaderHost
import com.dev.composereader.compose.host.rememberReaderState
import com.dev.composereader.compose.registry.ReaderRegistry
import com.dev.composereader.compose.render.TextBookRenderer
import com.dev.composereader.core.model.Book
import com.dev.composereader.core.model.BookSource
import com.dev.composereader.core.model.Locator
import com.dev.composereader.text.fb2.Fb2Opener
import com.dev.composereader.text.txt.TxtOpener
import okio.Path

val readerRegistry = ReaderRegistry(
    openers = listOf(TxtOpener(), Fb2Opener()),
    renderers = listOf(TextBookRenderer()),
)

suspend fun openLocalBook(path: Path): Book =
    readerRegistry.open(BookSource.FileSource(path))

@Composable
fun ReadingScreen(
    bookId: String,
    book: Book,
    savedPosition: Locator?,
    modifier: Modifier = Modifier,
) {
    key(bookId) {
        val initialPosition = savedPosition
            ?.takeIf { it.sectionIndex in 0 until book.sectionCount }
            ?: Locator()
        val state = rememberReaderState(initialLocator = initialPosition)

        ReaderHost(book, readerRegistry, modifier = modifier, state = state)
    }
}
```

Загрузите сохранённую позицию до первого создания `ReaderState`. Если позиция приходит позже, используйте `state.goTo(locator)` после привязки `ReaderHost` к книге. Ключ `bookId` разделяет состояния разных книг. Если приложение подменяет содержимое под тем же id, включите в ключ версию источника или идентификатор сессии.

`Book` принадлежит тому, кто его открыл. Вызовите `close()`, когда экран или сессия больше им не пользуются. Например, в демоприложении `ReaderViewModel` держит книгу открытой при возврате в библиотеку, чтобы пользователь мог продолжить чтение. Для файла из Android Storage Access Framework приложение само управляет разрешением и адаптером источника.

## Что хранит приложение

| Данные | Как использовать |
|---|---|
| Идентификатор книги и версия источника | Сопоставьте их с файлом, URI или записью каталога приложения. |
| Позиция чтения | Сохраняйте `ReaderState.locator` вместе с id книги и параметрами нарезки. [Пример наблюдения за позицией](compose/README.md#позиция-и-навигация). |
| Аннотации | Сохраните `TextAnchor` вместе с цветом, заметкой или тегами. Преобразуйте актуальные якоря в `TextHighlight` перед отображением. [Модель и восстановление якорей](core-model/README.md#позиция-и-текстовые-якоря). |
| Тема и типографика | Храните выбор пользователя и задавайте его через `ReaderStyle`. |
| Кеш FB2 | Укажите директорию и правило идентификации источника. Записи кеша можно перестроить из исходника. |

## Как расширить библиотеку

- **Читать из своего хранилища.** Реализуйте [`BookSource`](core-model/README.md#свой-источник) либо [`SeekableBookSource`](txt/README.md#свой-источник-с-произвольным-доступом) и продолжайте использовать готовый парсер.
- **Добавить формат.** Реализуйте [`BookOpener`](core-model/README.md#свой-opener) и возвращайте `TextBook`, если содержимое можно выразить заголовками, абзацами и изображениями.
- **Добавить оформление вокруг текста или заменить отображение.** Реализуйте [`BookRenderer`](compose/README.md#свой-рендерер). Можно делегировать отрисовку текста `TextBookRenderer`, сохранив штатные выделение и навигацию.

## Несколько документов в одном ридере

Для сборника можно создать один `TextBook` с суммарным `sectionCount`. Его `sectionLoader` переводит глобальный индекс в пару «том и локальная секция». Аналогично пересчитайте позиции оглавления. Для нескольких томов с изображениями или внутренними ссылками включайте идентификатор тома в ссылки, чтобы одинаковые `cover.jpg` или `#note1` разрешались в своём документе. При закрытии сборника закройте книги, которыми он владеет.

Сохраняйте закладки сборника в координатах исходной книги, если порядок томов может меняться. Пример с фиксированным составом и одним источником ресурсов доступен в [DemoCollection.kt](../sample/src/main/kotlin/com/dev/composereader/sample/data/DemoCollection.kt).

Готовое отображение рассчитано на вертикальную секционную прокрутку. Встроенные парсеры поддерживают TXT и FB2. Поиск по всей книге, постраничный режим и озвучку приложение может реализовать на своей стороне. Связку реестра, открытия файлов, навигации и выделения можно посмотреть в [сэмпле](../sample/src/main/kotlin/com/dev/composereader/sample/).
