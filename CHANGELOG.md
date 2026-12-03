# Changelog

## 1.2.0 (unreleased)

- `RichTextContent`: text in mixed styles within a paragraph. `TextRun`s are bold, italic, underlined, struck
  through (`TextStyle`, any combination) or linked (a link annotation over the text); `RichParagraph`s are plain
  paragraphs, empty lines or list items whose label (such as "•" or "3.") stands right-aligned in a hanging indent.
  Wrapped by the measured width of each word (a word stays together when its letters change style; a word wider
  than the line is broken), or printed on one line without `wrap`, e.g. in a table cell.
- `RuleContent`: a solid horizontal rule.
- `TextLineContent` is unchanged.

## 1.1.0 (2026-12-01)

- `QrCodeContent`: a QR code of a text (such as a link), drawn as vector graphics at a given size. Encoded by
  Project Nayuki's [QR Code generator library](https://www.nayuki.io/page/qr-code-generator-library) (MIT
  License, a 40 KB jar without dependencies), a new dependency.
- `ImageContent` can be placed like text: left, centre or right aligned at an x offset. Without one it is still
  centred on the page. `setBorder(colour, width)` frames it.
- `DottedLineContent`: a dotted rule across the page, e.g. between the rows of a striped table.
- Any line can overhang the lines below it (`setOverhang`): it is drawn at its full height, but the next line
  starts higher, e.g. under the descenders of a logo. Page breaks still make room for the full height.
- `TextLineContent.setMaxWidth`: wraps text narrower than the page and alignment allow, e.g. centred text that must
  keep clear of something beside it.

## 1.0.0 (unreleased)

First public version, extracted from the PDF code of reciperocity.com.

- Layout engine (`PdfGenerator`) with text, image, filled-bar and space lines, word wrapping, page breaks and a
  page footer.
- Fonts: the standard PDF fonts (`FontSet.SERIF`, `SANS_SERIF`, `MONOSPACED`), or TrueType fonts the caller
  supplies (`PdfFont.trueType`: file, class path resource or any source), read once and subset-embedded. No fonts
  are bundled.
- Text is drawn as far as the font allows: composed to NFC, any line break starts a paragraph, tabs become spaces,
  other control characters are dropped, characters without a glyph print as `?` instead of failing the document.
- Apache License 2.0.
