package com.dev.composereader.sample

internal val demoText = """
    ComposeReader TXT demo

    This demo is an in-memory string. From the library, open a real .txt or .fb2
    file from your device through the Storage Access Framework.

    The TXT opener indexes byte offsets once and then loads one section on demand.
    The demo uses 512-byte sections so that a small text is split into many parts.

    Each paragraph below is separated by a blank line, and those blank lines are used
    as safe section boundaries. UTF-8 and windows-1251 characters are never split in
    the middle because boundaries are placed on newline bytes.

    Use Prev / Next or Jump to navigate.
    Navigation goes through ReaderState.goToSection / nextSection / previousSection.
    The renderer asks the book for one section at a time and prefetches its neighbors.

    The section counter and progress come from ReaderState.locator. The locator is
    updated from the first visible item of the LazyColumn, independent of font size.

    Open the style panel ("Aa") to change ReaderStyle: font size, line height and
    sepia colors. The preview also shows book metadata and links in the top bar.

    The FB2 demo exercises TOC entries, headings, bold, italic, strikethrough and
    internal links. Clicking a link calls TextBookRenderer.onLinkClick and shows a
    snackbar with the link reference.

    Open Marks to save this position, change the text size with Aa, then return
    to the bookmark. A bookmark stores a character offset within the section.

    If a file cannot be opened, the error is shown instead of crashing the app.
    Unsupported extensions are rejected by canOpen() before any parsing starts.

    Random access is the key idea: open once, build an index, then seek to the
    requested section instead of reading the whole book again.

    For large FB2 books the parser stores sections in a disk cache keyed by size and
    modification time. The index is small and loading a section reads only its byte
    range. TXT sections target a byte size and end at a line break.

    TXT uses numbered sections. FB2 exposes chapter titles in Contents.

    Try the TXT + FB2 collection from the library to scroll from this document
    straight into the FB2 volume in the same reader.

    BookSource is intentionally not sealed. This sample defines UriBookSource outside
    core-model and still uses the same ReaderRegistry pipeline.

    The parser modules stay pure JVM. There is no Android or Compose code in
    core-model, txt or fb2; the sample wires openers, renderer, state and host manually.

    This is the end of the generated TXT demo content.
""".trimIndent()

internal val demoFb2 = """
    <?xml version="1.0" encoding="utf-8"?>
    <FictionBook xmlns="http://www.fictionbook.org/FictionBook2.0">
      <description>
        <title-info>
          <book-title>Demo FB2 Book</book-title>
          <author>
            <first-name>Jane</first-name>
            <last-name>Doe</last-name>
          </author>
        </title-info>
      </description>
      <body>
        <section>
          <title><p>Chapter One</p></title>
          <p>Hello from the first FB2 section.</p>
          <p>This paragraph has <strong>bold</strong>, <emphasis>italic</emphasis>,
          <strikethrough>struck</strikethrough> and <a href="https://example.com">link</a> spans.</p>
          <p>It also has an internal <a href="#n1">footnote link</a> handled by onLinkClick.</p>
          <p>The FB2 parser streams XML and loads embedded resources on demand.</p>
        </section>
        <section>
          <title><p>Chapter Two</p></title>
          <p>Sections are loaded by index. The parser streams the file and caches sections on disk.</p>
          <p>The same reader UI works for TXT and FB2 because both openers return TextBook.</p>
        </section>
        <section>
          <title><p>Chapter Three</p></title>
          <p>Open the TOC from the top bar and jump to another chapter via ReaderState.goTo.</p>
        </section>
      </body>
      <body name="notes">
        <section>
          <title><p>Notes</p></title>
          <p>Footnote n1: internal links pass their href to TextBookRenderer.onLinkClick.</p>
        </section>
      </body>
    </FictionBook>
""".trimIndent()
