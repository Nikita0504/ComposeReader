# ComposeReader

Jetpack Compose-библиотека для чтения текстовых книг (TXT, FB2) с ленивой загрузкой по секциям.

Библиотека не хранит пользовательские данные: позицию чтения, настройки стилей и аннотации сохраняет приложение. ComposeReader отвечает за открытие книги, построение индекса, загрузку секций по требованию, рендеринг текста, навигацию, выделение текста и отображение подсветок.

## Модули и артефакты

| Модуль | Назначение |
|---|---|
| `core-model` | Модели и контракты: `Book`, `BookSource`, `BookOpener`, `Locator`, `TextAnchor`, `TextSelection`, `TextBlock`, `TextBook`. Без Android и Compose. |
| `txt` | `TxtOpener` и `TxtEncoding`: ленивый индекс TXT по байтовым смещениям. |
| `fb2` | `Fb2Opener`, `Fb2CacheKey`: потоковый парсер FB2 и опциональный дисковый кэш секций. |
| `compose` | `ReaderRegistry`, `ReaderHost`, `ReaderState`, `ReaderStyle`, `TextBookRenderer`, `TextHighlight`, `SelectionAction`. |

Публикация настроена для группы `com.dev.composereader` и четырёх артефактов: `core-model`, `txt`, `fb2`, `compose`. Версия по умолчанию — `1.0.0-SNAPSHOT` (см. `gradle.properties`).

```kotlin
repositories {
    mavenLocal() // если артефакты опубликованы локально через publishToMavenLocal
    google()
    mavenCentral()
}

dependencies {
    implementation("com.dev.composereader:core-model:1.0.0-SNAPSHOT")
    implementation("com.dev.composereader:txt:1.0.0-SNAPSHOT")
    implementation("com.dev.composereader:fb2:1.0.0-SNAPSHOT")
    implementation("com.dev.composereader:compose:1.0.0-SNAPSHOT")
}
```

Требования: Android `minSdk 24`, Kotlin/JVM target 11 для модулей-парсеров, Compose-приложение для модуля `compose`. Модуль `compose` подключает Compose BOM `2026.02.01`; приложение должно быть настроено на Compose (Compose compiler plugin).

## Quick start

### 1. Создайте реестр

```kotlin
val registry = remember {
    ReaderRegistry(
        openers = listOf(
            TxtOpener(
                encoding = TxtEncoding.UTF_8,
                sectionSizeBytes = 4096,
            ),
            Fb2Opener(),
        ),
        renderers = listOf(TextBookRenderer()),
    )
}
```

Реестр явный: без reflection и ServiceLoader. `findOpener`/`findRenderer` возвращают первый подходящий элемент в списке.

`Fb2Opener()` при открытии проходит весь XML для построения оглавления и удерживает до 64 разобранных секций. При переходе за пределы этого диапазона парсер заново открывает источник и читает XML с начала до конца нужного диапазона. Источник должен поддерживать повторное открытие и оставаться неизменным.

Для больших FB2 и частых переходов используйте дисковый кэш. В этом режиме парсер записывает секции при первом проходе, а затем читает нужную секцию по индексу. Функция `cacheKeyOf` должна возвращать стабильный id источника, размер и время изменения.

```kotlin
Fb2Opener(
    cacheRoot = context.cacheDir.toOkioPath(),
    cacheKeyOf = { source -> Fb2CacheKey(id = ..., size = ..., lastModified = ...) },
)
```

Это кэш только результатов парсинга, а не хранилище позиций или аннотаций; его можно очищать.

### 2. Откройте `BookSource`

```kotlin
val book = registry.open(BookSource.FileSource(path)) // path: okio.Path
```

Для Android `Uri` реализуйте свой `BookSource` (лучше сразу `SeekableBookSource`) — интерфейс намеренно не `sealed`. Пример есть в `sample`: `PreviewSources.kt`. У источника должно быть имя с расширением `.txt` или `.fb2`: `canOpen` у встроенных опенеров проверяет `source.name`. Если расширение не подходит, ни один opener не будет выбран и `registry.open` бросит исключение.

Книга — ресурс: закрывайте её, например через `DisposableEffect`:

```kotlin
DisposableEffect(book) {
    onDispose { book.close() }
}
```

### 3. Передайте книгу в `ReaderHost`

```kotlin
val readerState = rememberReaderState()
LaunchedEffect(book) {
    savedLocator?.let { readerState.goTo(it) }
}

ReaderHost(
    book = book,
    registry = registry,
    state = readerState,
    style = readerStyle,
    highlights = highlights,
    selectionActions = selectionActions,
    onSelectionChange = { selection ->
        // selection == null, когда выделение снято
    },
    onSelectionAction = { action, selection ->
        when (action.id) {
            "copy" -> copyToClipboard(selection.selectedText)
            "highlight" -> saveHighlight(selection.anchors)
        }
    },
    modifier = Modifier.fillMaxSize(),
)
```

`ReaderHost` сам загружает секции по мере прокрутки через `Book.loadSection`, кэширует последние секции и показывает `TextBook` через `TextBookRenderer`. `book.toc` можно использовать для оглавления, `readerState.goToSection`/`goTo`/`nextSection`/`previousSection` — для навигации. Методы навигации требуют, чтобы `ReaderHost` уже был привязан к книге (иначе `IllegalStateException`), и проверяют границы секций (`IllegalArgumentException`).

Если позиция уже известна при создании состояния, можно передать её сразу:

```kotlin
val readerState = rememberReaderState(initialLocator = savedLocator ?: Locator())
```

`ReaderState.Saver` сохраняет состояние только при смене конфигурации (поворот экрана и т.п.). Для перезапуска приложения позицию нужно сохранять на диск самостоятельно.

### 4. Сохраняйте `Locator` по стабильному id книги

```kotlin
val bookId: String = stableBookId(source) // НЕ System.identityHashCode(book)

LaunchedEffect(book, bookId) {
    snapshotFlow { readerState.locator }
        .distinctUntilChanged()
        .collect { locator ->
            positionStore.save(bookId, locator)
        }
}
```

`snapshotFlow` даёт наблюдаемый поток позиции, потому что отдельного `Flow` у `ReaderState` нет. В продакшене обновления стоит троттлить/дебаунсить. `bookId` — ваш стабильный идентификатор (например, id документа или хэш URI), одинаковый между запусками.

При открытии книги читайте сохранённую позицию и вызывайте `readerState.goTo(savedLocator)` после привязки `ReaderHost`. Если сохранённый `sectionIndex` больше `book.sectionCount - 1`, позиция устарела: приложение должно решить, что делать (открыть начало, искать по текстовому якорю и т.д.), не передавая его в `goTo` без проверки.

## Разделение ответственности

| ComposeReader | Приложение |
|---|---|
| Открывает `BookSource`, строит лёгкий индекс, загружает секции по требованию | Выбирает файл/URI, владеет разрешениями на доступ, создаёт и закрывает `BookSource`/`Book` |
| Парсит TXT/FB2 в `TextBook` и `TextBlock` | Хранит стабильный id книги и сопоставляет его с источником |
| Рендерит `ReaderHost`, `TextBookRenderer`, выделение и подсветки | Хранит `ReaderStyle`, выбранную тему и настройки шрифта |
| Держит временное UI-состояние (`ReaderState`) и кэши секций/картинок | Хранит `Locator`, позиции закладок, аннотации, заметки и теги |
| Вызывает `onSelectionChange`/`onSelectionAction` и рисует переданные `TextHighlight` | Решает, что делают действия меню: копирование, шаринг, создание подсветки/заметки |
| FB2-кэш секций по `Fb2CacheKey` (опционально) | Указывает `cacheRoot`, ключ кэша и может очищать кэш |

В библиотеке нет базы данных, `DataStore`, файла настроек или глобального реестра книг. Всё, что должно пережить перезапуск, сохраняет приложение.

## Контракты

### `Book`, `BookSource`, `BookOpener`

- `Book` — `metadata`, `toc`, `sectionCount`, `suspend loadSection(index)`, `suspend loadResource(ref)`, `close()`. Секции загружаются по требованию; парсер не обязан держать всю книгу в памяти.
- `TextBlock` бывает `Paragraph` (с `TextSpan`: Bold, Italic, Link, Strikethrough), `Heading` (уровень и текст) и `Image` (ссылка на ресурс и alt).
- `BookSource` — `name`, `open(): okio.Source`. `BookSource.FileSource` и `BookSource.BytesSource` уже реализуют `SeekableBookSource`. Для случайного доступа реализуйте `SeekableBookSource.openSeekable()`. Не-`SeekableBookSource` для TXT тоже поддерживается (файл переоткрывается и пропускается до нужного смещения), но это медленнее.
- `BookOpener` — `canOpen(source)` и `suspend open(source)`. Встроенные открыватели возвращают `TextBook`.
- `ReaderRegistry(openers, renderers)` — явный список. `TextBookRenderer` поддерживает только `TextBook`; для собственного типа `Book` нужен свой `BookRenderer`.

### `ReaderState` и `ReaderHost`

- `ReaderState.locator` — текущая позиция; обновляется при прокрутке рендерером. `ReaderState.activeSelection` — текущее выделение в координатах модели или `null`. Выделение временное: не сохраняется `Saver`, сбрасывается при навигации, нажатии на текст, привязке новой книги.
- `ReaderState.sectionCount`, `currentSectionIndex`, `listState` доступны для UI. `listState` привязан к `LazyColumn` встроенного рендерера.
- `ReaderHost` принимает `book`, `registry`, `state`, `style`, `highlights`, `selectionActions`, `onSelectionChange`, `onSelectionAction`.
- `onSelectionChange` вызывается при старте композиции и при каждом изменении `activeSelection`, включая сброс в `null`.
- `SelectionAction(id, label, enabled)` — только описание кнопки. Библиотека не назначает поведение по `id`. Пустой `selectionActions` скрывает меню, но выделение и `activeSelection` продолжают работать.
- `TextHighlight(anchor, backgroundColor, textColor, underline)` — подсветка диапазона. Диапазоны за пределами текста обрезаются, якоря для image-блоков игнорируются. Цвет ссылки имеет приоритет над `TextHighlight.textColor`.

### `ReaderStyle`

`ReaderStyle` задаёт размер и высоту строки, шрифт, цвет текста/фона, отступы, интервалы, цвета выделения и меню выделения. Готовые пресеты: `ReaderStyle.Light`, `Dark`, `Sepia`. Значения `Color.Unspecified` берутся из текущей темы/значений по умолчанию.

Текущие ограничения стилей: заголовки и плейсхолдеры используют типографику `MaterialTheme`, цвет ссылки зафиксирован (`0xFF1565C0`). Это не входит в задачу текущей версии, но важно учитывать, если нужен полностью собственный дизайн.

## `Locator` и `TextAnchor`

### `Locator` — позиция чтения

```kotlin
data class Locator(
    val sectionIndex: Int = 0,
    val offset: Int = 0,
    val progress: Float? = null,
)
```

`sectionIndex` — индекс для `Book.loadSection`. Смещение `offset` измеряется в кодовых единицах UTF-16, как индекс в Kotlin `String`. Текст заголовков и абзацев внутри секции учитывается подряд без разделителей. Изображения не увеличивают смещение. Рендерер сохраняет начало видимой строки и при изменении вёрстки переходит к строке с нужным символом в пределах доступной прокрутки.

`progress` учитывает номер секции и долю текста до текущей строки. Секции имеют одинаковый вес. В конце прокручиваемой книги значение достигает 1.

**Миграция закладок.** Если приложение сохраняло пиксельные смещения, оставьте `sectionIndex` и сбросьте `offset` в 0 для старых записей. `ReaderState.Saver` автоматически сбрасывает смещение при чтении старого четырёхэлементного состояния.

`Locator` не задаёт текстовый диапазон и не содержит цитаты. Он подходит для «где я остановился», но не для аннотаций.

### `TextAnchor` — привязка текстового диапазона

```kotlin
data class TextAnchor(
    val sectionIndex: Int,
    val blockIndex: Int,
    val start: Int,
    val end: Int,
    val selectedText: String,
    val contextBefore: String? = null,
    val contextAfter: String? = null,
)
```

- Адресует диапазон внутри одного текстового блока (`Paragraph` или `Heading`): секция, индекс блока в загруженной секции, смещения в символах ( `start` включительно, `end` исключительно).
- `selectedText` — цитата, выбранная при создании якоря. Это подсказка для восстановления: при изменении разметки или нарезки `start`/`end` могут перестать совпадать с текстом, а цитата и контекст помогут найти фрагмент заново.
- `contextBefore`/`contextAfter` — необязательные короткие подсказки из того же блока (не из соседних блоков и секций), рекомендуемая длина — до `TextAnchor.MAX_CONTEXT_LENGTH` (32).
- Валидация: индексы и `start` неотрицательны, `end > start`, `selectedText` не пустой. Якоря никогда не относятся к image-блокам.
- `TextSelection` — упорядоченный список `TextAnchor` по `(sectionIndex, blockIndex)`, не более одного на блок. Многострочное/мультиблочное выделение содержит отдельный якорь на каждый затронутый блок. `selectedText` у `TextSelection` склеивает фрагменты через `\n`.

Для позиционных закладок используйте `Locator`; для выделений, подсветок, заметок и цитат — `TextAnchor`/`TextSelection`.

### `TextAnchorResolver`

`TextAnchorResolver` восстанавливает якорь после изменения разметки или нарезки:

- `resolveInBlock(anchor, blockText)` — в пределах известного текста блока;
- `resolveInSection(anchor, sectionIndex, blocks)` — по блокам заново разобранной секции (якорь может перейти в другой блок этой секции);
- `resolveInBook(anchor, book, maxSectionDistance = 1)` — `suspend`, загружает только секции вокруг исходной.

Алгоритм сначала проверяет исходную позицию; если цитаты там уже нет, ищет `selectedText` и выбирает совпадение по контексту. При равенстве голосов предпочитает исходный блок/секцию, а при неоднозначности возвращает `null` — лучше не подсветить неверный фрагмент, чем подсветить случайный. Контекст у успешно разрешённого якоря обновляется из нового текста.

Рекомендуемая схема для приложения:

1. Сохранять `TextAnchor` вместе со своей моделью аннотации (цвет, заметка, теги — ваши поля).
2. При открытии книги вызывать `TextAnchorResolver.resolveInBook` (для каждого якоря `TextSelection` — отдельно) или `resolveInSection`, если известна секция.
3. Если резолвер вернул `null`, не рисовать подсветку в случайном месте: пометить аннотацию как «требует миграции»/показать пользователю.
4. Передавать успешно разрешённые `TextHighlight` в `ReaderHost`.

```kotlin
val resolvedHighlights = savedAnnotations.mapNotNull { annotation ->
    TextAnchorResolver.resolveInBook(annotation.anchor, book)?.let { anchor ->
        TextHighlight(
            anchor = anchor,
            backgroundColor = annotation.color,
        )
    }
}
```

## Нарезка и стабильность `sectionIndex`

`sectionIndex` и `blockIndex` стабильны только для одного открытого `Book` с той же нарезкой. Они не являются глобальным идентификатором текста.

- **TXT.** Нарезка зависит от `TxtEncoding` и `sectionSizeBytes` (по умолчанию 4096 байт), а также от версии алгоритма индексатора. Кодировка задаётся явно: библиотека не угадывает UTF-16 endianness и не определяет кодировку по BOM; ведущий BOM снимается с первой секции. Граница секции ставится на переводе строки после достижения целевого размера; физическая строка никогда не разрезается, поэтому очень длинная строка может дать секцию больше целевого размера. При смене кодировки, `sectionSizeBytes` или логики нарезки индексы секций и блоков могут измениться.
- **FB2.** Нарезка зависит от структуры документа, логики парсера и версии библиотеки. Дисковый кэш перестраивается, если изменился `Fb2CacheKey` (`id`, `size`, `lastModified`), но смена версии парсера/нарезки требует отдельного решения приложения (например, сброса кэша и миграции аннотаций).
- **Что сохранять.** Вместе со стабильным `bookId` сохраняйте параметры открытия, влияющие на нарезку (как минимум для TXT: `encoding`, `sectionSizeBytes`), формат и версию нарезки/парсера. Иначе после обновления приложения старый `Locator.sectionIndex` может указывать на другое место или оказаться за пределами `sectionCount`.
- **Миграция.** Для аннотаций используйте `TextAnchor.selectedText`/контекст и `TextAnchorResolver`. Для позиции чтения автоматической миграции `Locator` по тексту в v1 нет: нужно либо сохранять собственный текстовый якорь позиции, либо явно обрабатывать устаревший `Locator` (например, открывать начало или искать по сохранённой цитате).

## Ограничения v1

Чего библиотека не делает:

- не хранит позицию чтения, стили, аннотации, заметки и настройки — это ответственность приложения;
- нет поиска по книге;
- нет постраничного режима и анимации перелистывания — только вертикальный `LazyColumn` с секциями;
- нет TTS/озвучки;
- нет PDF, Markdown и EPUB (поддерживаются только TXT и FB2);
- нет встроенного file picker и Android `Uri` источника — реализуйте `BookSource` в приложении (пример в `sample`);
- нет автоопределения кодировки TXT и определения UTF-16 endianness по BOM;
- нет всплывающих сносок/примечаний: внутренние ссылки FB2 передаются в `TextBookRenderer.onLinkClick` как ссылка, примечания могут быть отдельными секциями;
- нет автоматической миграции `Locator` при смене нарезки; для аннотаций есть `TextAnchorResolver`;
- не полностью управляемая типографика через `ReaderStyle`: заголовки/плейсхолдеры/ошибки используют `MaterialTheme`, цвет ссылки захардкожен;
- `ReaderState.listState` публичен и привязан к `LazyColumn`; отдельного наблюдаемого `Flow` позиции нет — используйте `snapshotFlow { readerState.locator }`;
- внутренний id книги в рендерере — `System.identityHashCode(book)` (для кэшей внутри процесса); для персистентности используйте собственный стабильный `bookId`.

## Sample

Модуль `sample` — демонстрационное приложение: file picker через Storage Access Framework, пример `SeekableBookSource` поверх `Uri`, FB2-кэш, навигация, TOC, стили, копирование и подсветки. Он показывает ручную сборку `ReaderRegistry`/`ReaderHost`; данные в нём хранятся в памяти.

## Публикация (для мейнтейнеров)

Публикация настроена в convention-плагинах `build-logic`:

- `composereader.jvm.library` (`core-model`, `txt`, `fb2`) подключает `maven-publish`, `sourcesJar` и публикацию `MavenPublication` из `java`-компонента;
- `composereader.android.library` (`compose`) включает `maven-publish`, `publishing.singleVariant("release")` с `sourcesJar` и публикацию `release`-компонента;
- общие POM-метаданные (groupId/artifactId/version, имя, описание, лицензия, developer, SCM) и подпись находятся в `build-logic/convention/src/main/kotlin/com/dev/composereader/Publishing.kt`.

Версия и группа задаются в `gradle.properties` (`group=com.dev.composereader`, `version=1.0.0-SNAPSHOT`). Версию можно переопределить при запуске:

```bash
./gradlew publishToMavenLocal -Pversion=1.0.0
```

Локальная проверка:

```bash
./gradlew publishToMavenLocal
```

Публикуются четыре артефакта с исходниками в `~/.m2/repository/com/dev/composereader/` (`core-model`, `txt`, `fb2`, `compose`).

Подпись включается автоматически, если заданы `signingKey` (ASCII-armored PGP-приватный ключ) и `signingPassword` через Gradle properties или переменные окружения `SIGNING_KEY`/`SIGNING_PASSWORD`. Без ключа `publishToMavenLocal` работает без подписи.

Для удалённого репозитория задайте `publishRepositoryUrl` (или `PUBLISH_REPOSITORY_URL`), опционально `publishRepositoryName` (по умолчанию `remote`), `publishUsername`/`publishPassword` (или `PUBLISH_USERNAME`/`PUBLISH_PASSWORD`), затем выполните `./gradlew publish`. Лицензия в POM — Apache-2.0; при необходимости измените метаданные в `Publishing.kt` и файл `LICENSE`.
