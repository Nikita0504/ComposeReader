ComposeReader: a Jetpack Compose library for reading text books (TXT, FB2, Markdown; PDF later) with lazy, section-based loading. Package root: com.dev.composereader.
Modules

    core-model - pure Kotlin multiplatform-ready model (currently Kotlin/JVM). No Android, no Compose, no JVM-only APIs. Contains Book, BookMetadata, TocEntry, Locator, BookSource, BookOpener, TextBook, TextBlock, TextSpan.

    txt, fb2, markdown - parsers only. Depend on core-model and nothing else from this repo. Each exposes one public *Opener class.

    compose - Android + Compose. Contains BookRenderer, ReaderRegistry, ReaderHost, ReaderState, ReaderStyle, TextBookRenderer.

    sample - demo app. Never imported by library modules.

Dependency rule: format modules -> core-model <- compose. Format modules must never depend on compose or on each other.
Commands

    Build all: ./gradlew assembleDebug

    Unit tests (JVM): ./gradlew test

    One module: ./gradlew :txt:test

    Single test: ./gradlew :txt:test --tests "com.dev.composereader.text.txt.TxtSectionIndexerTest"

    Compose UI tests (needs device/emulator): ./gradlew :compose:connectedDebugAndroidTest

    Local publish check: ./gradlew publishToMavenLocal

Run ./gradlew test assembleDebug before saying a task is done. Fix every failure and re-run.
Architecture rules

    Multiplatform readiness (no KMP structure change now): keep the current Kotlin/JVM and Android targets, Gradle plugins and source layout unchanged. Write core-model and format modules against multiplatform-ready libraries (okio for I/O, platform-independent encoding types such as TxtEncoding with pure-Kotlin decoders) so a future switch to Kotlin Multiplatform needs no parser rewrite. Do not add new java.io, java.nio.charset, or other JVM-only APIs there; keep the legacy JVM-only XML parser adapter isolated in fb2. Keep Android/Compose code in compose and sample. Switching library modules to Kotlin Multiplatform or adding non-JVM targets requires explicit approval from the author first.

    A parser never returns the whole book as one String. Book exposes sectionCount and suspend loadSection(index); build a cheap index on open, read content on demand.

    TXT: index by byte offsets, split only on newline code units according to the encoding (UTF-8, Windows-1251, UTF-16LE/BE), read via a platform-independent seekable source (not java.io.RandomAccessFile).

    TextBlock uses plain String + TextSpan ranges. Never use AnnotatedString or any Compose type in core-model or format modules; the renderer converts spans.

    Locator is font-independent: sectionIndex + character offset. Never store page numbers.

    Formats are registered explicitly: ReaderRegistry(openers = listOf(...), renderers = listOf(...)). No reflection, no ServiceLoader, no auto-discovery.

    Blocking I/O runs on Dispatchers.IO. Parsers must be cancellable and must close every stream/seeker (use {}).

Kotlin style

    explicitApi() is on in library modules: every public declaration needs public and an explicit type.

    Helpers are internal and live in their own top-level files, not nested private classes inside the opener.

    One public class per file; file name = class name. Keep files under ~200 lines.

    No !!. Prefer val, immutable collections, data class, sealed interfaces.

    No Android imports in core-model or format modules.

    Do not add dependencies without asking. Versions live only in gradle/libs.versions.toml.

Package layout

    Package declarations must match the directory layout. Group files by feature/layer into subpackages instead of keeping the module flat.

    compose layout:
        com.dev.composereader.compose.host - ReaderHost, rememberReaderState
        com.dev.composereader.compose.registry - ReaderRegistry
        com.dev.composereader.compose.state - ReaderState
        com.dev.composereader.compose.style - ReaderStyle
        com.dev.composereader.compose.render - BookRenderer, TextBookRenderer and internal rendering helpers (blocks, effects, images)

    Internal helpers stay in their own top-level files in the same feature subpackage as their consumer, not in a shared "utils" package.

    New compose files must go into the matching feature subpackage; do not add files to the package root.

    Tests mirror the package layout of the code they test, for example androidTest ...compose.state.ReaderNavigationTest.

Compose rules

    Composables are stateless; hoist state (rememberReaderState() pattern). State classes are @Stable/@Immutable.

    Public composables take modifier: Modifier = Modifier as the first optional parameter.

    Do not hardcode MaterialTheme; take colors/fonts from ReaderStyle.

    Use LazyColumn with stable keys for sections; never render a whole book in one Text.

    Collect flows with collectAsStateWithLifecycle.

Testing

    Parsers: JUnit tests on JVM with fixtures in src/test/resources (include windows-1251, BOM, empty file, no trailing newline, CRLF, file larger than the section size).

    Test index boundaries directly (internal classes are visible to tests in the same module).

    Every BookOpener must pass the shared contract test (canOpen, section count > 0, loadSection for every index, close).

    Renderers: Compose UI tests with createComposeRule().

    Bug fix = add a failing test first.

Boundaries

Always: follow the dependency rule, add tests with new code, keep the public API small.
Ask first: new modules, new dependencies, any change to Book / BookOpener / Locator (public contracts), switching library modules to Kotlin Multiplatform or adding targets, changing Gradle/AGP/Kotlin versions.
Never: commit local.properties, keystores or tokens; make helpers public to "make it compile"; catch and swallow exceptions silently; edit generated files; rewrite unrelated code in the same change.
Done means

Code compiles, ./gradlew test passes, no new public API unless requested, KDoc on every public declaration. Report what you ran and its output.