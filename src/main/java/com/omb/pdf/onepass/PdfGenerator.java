/*
 * Copyright 2024-2026 Marco Dorfliger
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.omb.pdf.onepass;

import org.apache.commons.text.WordUtils;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.pdmodel.interactive.action.PDActionURI;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDBorderStyleDictionary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Color;
import java.io.IOException;
import java.io.OutputStream;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Lays out {@link DocumentContent}s on pages and writes the PDF. Usage:
 * <pre>
 * try (PdfGenerator generator = new PdfGenerator(contents, FontSet.SANS_SERIF, footer)) {
 *     generator.setPageInfo(PDRectangle.A4, PdfGenerator.MARGIN, PdfGenerator.FOOTER, PdfGenerator.LINE_PADDING);
 *     generator.calculatePlacementAndExpandLines();
 *     generator.generatePdfDocument(out);
 * }
 * </pre>
 *
 * @author Marco Dorfliger
 */
public class PdfGenerator implements AutoCloseable {

    private static final Logger LOG = LoggerFactory.getLogger(PdfGenerator.class);

    public static final float MARGIN = 30;
    public static final float FOOTER = 40;
    public static final float LINE_PADDING = 6f;

    private PDRectangle pageSize = PDRectangle.A5;
    private float margin = MARGIN;
    private float footerMargin = FOOTER;
    private float linePadding = LINE_PADDING;

    private final Map<PdfFont, PDFont> fonts = new HashMap<>();
    private final Map<PdfFont, Map<Integer, Boolean>> glyphsByFont = new HashMap<>();

    /** what a character without a glyph in the font is printed as */
    public static final String MISSING_GLYPH = "?";

    private final List<DocumentContent> contents;
    private final PDDocument document;
    private final FontSet fontSet;
    private final PdfFooter footer;

    private int pageIdx;
    private int lineIdx;

    /**
     * @param fontSet the fonts of the footer (normal; the brand in italic)
     * @param footer  the footer on every page, or null for none
     */
    public PdfGenerator(List<DocumentContent> contents, FontSet fontSet, PdfFooter footer) {
        this.contents = Objects.requireNonNull(contents, "contents");
        this.fontSet = Objects.requireNonNull(fontSet, "fontSet");
        this.footer = footer;
        document = new PDDocument();
    }

    public void setPageInfo(PDRectangle pageSize, float sideMargin, float footerMargin, float linePadding) {
        this.pageSize = Objects.requireNonNull(pageSize, "pageSize");
        this.margin = sideMargin;
        this.footerMargin = footerMargin;
        this.linePadding = linePadding;
    }

    public PDRectangle getPageSize() {
        return pageSize;
    }

    public void calculatePlacementAndExpandLines() throws IOException {
        for (DocumentContent content : contents) {
            for (pageIdx = 0; pageIdx < content.getPages().size(); pageIdx++) {
                float y = pageSize.getHeight() - margin;
                lineIdx = 0;
                while (lineIdx < content.getPages().get(pageIdx).getLines().size()) {
                    LineContent line = content.getPages().get(pageIdx).getLines().get(lineIdx);
                    line.setY(y);
                    if (line instanceof TextLineContent textContent) {
                        y = expandTextLines(textContent, content);
                    } else if (line instanceof RichTextContent richContent) {
                        y = expandRichText(richContent, content);
                    } else {
                        float next = y - (line.getHeight() - line.getOverhang()) - (line.isBottomPadded() ? linePadding : 0f);
                        // the page break makes room for the full height, overhang included
                        float lowest = Math.min(next, y - line.getHeight());
                        y = line.isDoNotScroll() ? addContentToPage(line, y, y, content, true)
                                : addContentToPage(line, next, lowest, content, true);
                    }
                }
            }
        }
    }

    private float expandTextLines(TextLineContent content, DocumentContent documentContent) throws IOException {
        float y = content.getY();
        if (content.getText() == null || content.getText().isEmpty()) {
            float next = y - (content.isDoNotScroll() ? 0 : content.getHeight());
            y = addContentToPage(content, next, next, documentContent, true);
        } else {
            // any line break (\n, \r\n, \r, ...) starts a new paragraph
            String[] paragraphsTexts = content.getText().split("\\R");
            for (int i = 0; i < paragraphsTexts.length; i++) {
                String paragraphText = printable(content.getFont(), paragraphsTexts[i]);
                String[] lineTexts;
                if (content.isWrap()) {
                    float avgCharWidth = getFont(content.getFont()).getStringWidth(paragraphText) / paragraphText.length() / 1000 * content.getFontSize();
                    float lineWidth = calculateLineWidth(content);
                    int charsToEol = (int) (lineWidth / avgCharWidth);
                    lineTexts = WordUtils.wrap(paragraphText, charsToEol, "\n", true).split("\n");
                } else {
                    lineTexts = new String[]{paragraphText};
                }
                for (int j = 0; j < lineTexts.length; j++) {
                    TextLineContent tlc = new TextLineContent(lineTexts[j], content.getFont(), content.getFontSize(), content.getAlignment(), content.getXOffset(), false, content.isDoNotScroll(), content.isBottomPadded());
                    tlc.setX(Optional.ofNullable(content.getX()).orElse(calculateX(tlc, tlc.getText())));
                    tlc.setY(y);
                    float next = y - (tlc.isDoNotScroll() ? 0 : tlc.getHeight());
                    y = addContentToPage(tlc, next, next, documentContent, (i | j) == 0);
                }
            }
        }
        return y - (content.isBottomPadded() ? linePadding : 0);
    }

    /** a piece of a paragraph: text in one font and style, spaces, or a line break */
    private record Piece(Kind kind, String text, PdfFont font, Set<TextStyle> styles, String link, float width) {
        enum Kind {TEXT, SPACE, BREAK}
    }

    /** Builds the lines of one block of rich text, ending the current line where a new one must start. */
    private final class RichLineBuilder {
        private final RichTextContent content;
        private final List<RichTextLine> lines = new ArrayList<>();
        private final List<RichTextLine.Segment> segments = new ArrayList<>();
        private float x;

        RichLineBuilder(RichTextContent content) {
            this.content = content;
        }

        void add(Piece piece, float atX) {
            RichTextLine.Segment last = segments.isEmpty() ? null : segments.getLast();
            if (last != null && last.font().equals(piece.font()) && last.styles().equals(piece.styles())
                    && Objects.equals(last.link(), piece.link()) && Math.abs(last.x() + last.width() - atX) < 0.01f) {
                // same look, right after the last one: one segment
                segments.set(segments.size() - 1, new RichTextLine.Segment(last.text() + piece.text(), last.font(),
                        last.styles(), last.link(), last.x(), last.width() + piece.width()));
            } else {
                segments.add(new RichTextLine.Segment(piece.text(), piece.font(), piece.styles(), piece.link(), atX, piece.width()));
            }
            x = atX + piece.width();
        }

        void endLine() {
            lines.add(new RichTextLine(segments, content.getFontSize(), content.isDoNotScroll(), content.isBottomPadded()));
            segments.clear();
        }
    }

    private float expandRichText(RichTextContent content, DocumentContent documentContent) throws IOException {
        float y = content.getY();
        float left = Optional.ofNullable(content.getXOffset()).orElse(margin);
        float width = pageSize.getWidth() - margin - left;
        if (content.getMaxWidth() != null) {
            width = Math.min(width, content.getMaxWidth());
        }

        RichLineBuilder builder = new RichLineBuilder(content);
        if (content.isWrap()) {
            for (RichParagraph paragraph : content.getParagraphs()) {
                layoutParagraph(builder, paragraph, width);
            }
        } else {
            layoutSingleLine(builder);
        }
        if (builder.lines.isEmpty()) {
            builder.endLine();
        }

        for (int i = 0; i < builder.lines.size(); i++) {
            RichTextLine line = builder.lines.get(i);
            line.setX(left);
            line.setY(y);
            float next = y - (line.isDoNotScroll() ? 0 : line.getHeight());
            y = addContentToPage(line, next, next, documentContent, i == 0);
        }
        return y - (content.isBottomPadded() ? linePadding : 0);
    }

    /** the paragraph's text as pieces: words, spaces and line breaks, each in one font and style */
    private List<Piece> pieces(RichParagraph paragraph, FontSet fontSet, int fontSize) throws IOException {
        List<Piece> pieces = new ArrayList<>();
        for (TextRun run : paragraph.runs()) {
            PdfFont font = run.font(fontSet);
            String[] parts = run.text().split("\\R", -1);
            for (int i = 0; i < parts.length; i++) {
                if (i > 0) {
                    pieces.add(new Piece(Piece.Kind.BREAK, "", font, run.styles(), run.link(), 0));
                }
                String text = printable(font, parts[i]);
                int start = 0;
                while (start < text.length()) {
                    boolean space = text.charAt(start) == ' ';
                    int end = start;
                    while (end < text.length() && (text.charAt(end) == ' ') == space) {
                        end++;
                    }
                    String piece = text.substring(start, end);
                    pieces.add(new Piece(space ? Piece.Kind.SPACE : Piece.Kind.TEXT, piece, font, run.styles(), run.link(),
                            getWidth(font, piece, fontSize)));
                    start = end;
                }
            }
        }
        return pieces;
    }

    private void layoutParagraph(RichLineBuilder builder, RichParagraph paragraph, float width) throws IOException {
        RichTextContent content = builder.content;
        int fontSize = content.getFontSize();
        float indent = paragraph.label() != null ? Math.min(content.getListIndent(), width / 2) : 0;
        float right = width;
        builder.x = indent;
        if (paragraph.label() != null) {
            PdfFont font = content.getFontSet().normal();
            String label = printable(font, paragraph.label());
            float labelWidth = getWidth(font, label, fontSize);
            builder.add(new Piece(Piece.Kind.TEXT, label, font, Set.of(), null, labelWidth),
                    Math.max(0, indent - fontSize * 0.4f - labelWidth));
            builder.x = indent;
        }
        // a label alone does not count as text on the line
        boolean lineHasText = false;
        Piece pendingSpace = null;
        List<Piece> pieces = pieces(paragraph, content.getFontSet(), fontSize);
        int i = 0;
        while (i < pieces.size()) {
            Piece piece = pieces.get(i);
            if (piece.kind() == Piece.Kind.BREAK) {
                builder.endLine();
                builder.x = indent;
                lineHasText = false;
                pendingSpace = null;
                i++;
                continue;
            }
            if (piece.kind() == Piece.Kind.SPACE) {
                pendingSpace = lineHasText ? piece : null;
                i++;
                continue;
            }
            // a word: the text pieces up to the next space or break, even if their styles differ
            int end = i;
            float wordWidth = 0;
            while (end < pieces.size() && pieces.get(end).kind() == Piece.Kind.TEXT) {
                wordWidth += pieces.get(end).width();
                end++;
            }
            float spaceWidth = pendingSpace != null ? pendingSpace.width() : 0;
            if (lineHasText && builder.x + spaceWidth + wordWidth > right) {
                builder.endLine();
                builder.x = indent;
                lineHasText = false;
                pendingSpace = null;
                spaceWidth = 0;
            }
            if (pendingSpace != null) {
                builder.add(pendingSpace, builder.x);
                pendingSpace = null;
            }
            if (!lineHasText && wordWidth > right - indent) {
                // wider than the line: break it where it must
                for (int j = i; j < end; j++) {
                    Piece p = pieces.get(j);
                    StringBuilder part = new StringBuilder();
                    for (int k = 0; k < p.text().length(); ) {
                        String ch = new String(Character.toChars(p.text().codePointAt(k)));
                        k += ch.length();
                        // at least one character per line
                        boolean somethingOnLine = lineHasText || !part.isEmpty();
                        if (somethingOnLine && builder.x + getWidth(p.font(), part + ch, fontSize) > right) {
                            if (!part.isEmpty()) {
                                builder.add(withText(p, part.toString(), fontSize), builder.x);
                                part.setLength(0);
                            }
                            builder.endLine();
                            builder.x = indent;
                            lineHasText = false;
                        }
                        part.append(ch);
                    }
                    if (!part.isEmpty()) {
                        builder.add(withText(p, part.toString(), fontSize), builder.x);
                        lineHasText = true;
                    }
                }
            } else {
                for (int j = i; j < end; j++) {
                    builder.add(pieces.get(j), builder.x);
                }
                lineHasText = true;
            }
            i = end;
        }
        // the paragraph's last line (an empty paragraph is an empty line)
        builder.endLine();
    }

    private Piece withText(Piece piece, String text, int fontSize) throws IOException {
        return new Piece(piece.kind(), text, piece.font(), piece.styles(), piece.link(), getWidth(piece.font(), text, fontSize));
    }

    /** everything on one line: line breaks and paragraphs become spaces, list labels are put in front */
    private void layoutSingleLine(RichLineBuilder builder) throws IOException {
        RichTextContent content = builder.content;
        int fontSize = content.getFontSize();
        PdfFont normal = content.getFontSet().normal();
        float spaceWidth = getWidth(normal, " ", fontSize);
        builder.x = 0;
        boolean first = true;
        for (RichParagraph paragraph : content.getParagraphs()) {
            if (paragraph.isEmpty()) {
                continue;
            }
            if (!first) {
                builder.add(new Piece(Piece.Kind.SPACE, " ", normal, Set.of(), null, spaceWidth), builder.x);
            }
            first = false;
            if (paragraph.label() != null) {
                String label = printable(normal, paragraph.label()) + " ";
                builder.add(new Piece(Piece.Kind.TEXT, label, normal, Set.of(), null, getWidth(normal, label, fontSize)), builder.x);
            }
            for (Piece piece : pieces(paragraph, content.getFontSet(), fontSize)) {
                builder.add(piece.kind() == Piece.Kind.BREAK
                        ? new Piece(Piece.Kind.SPACE, " ", piece.font(), piece.styles(), piece.link(), getWidth(piece.font(), " ", fontSize))
                        : piece, builder.x);
            }
        }
        builder.endLine();
    }

    public float calculateLineWidth(TextLineContent content) {
        float xOffset = Optional.ofNullable(content.getXOffset())
                .orElse(getDefaultXOffset(content.getAlignment()));
        float width = switch (content.getAlignment()) {
            case LEFT -> pageSize.getWidth() - margin - xOffset;
            case RIGHT -> xOffset - margin;
            case CENTER -> Math.min(xOffset - margin, pageSize.getWidth() - margin - xOffset) * 2f;
        };
        return content.getMaxWidth() == null ? width : Math.min(width, content.getMaxWidth());
    }

    private float calculateX(TextLineContent content, String text) throws IOException {
        return alignedX(content.getAlignment(), content.getXOffset(), getWidth(content.getFont(), text, content.getFontSize()));
    }

    /**
     * @param xOffset anchor of the alignment; null = the default anchor (page margin or centre)
     * @return the left edge of an element {@code width} wide
     */
    private float alignedX(TextLineContent.Alignment alignment, Float xOffset, float width) {
        float anchor = Optional.ofNullable(xOffset).orElse(getDefaultXOffset(alignment));
        return switch (alignment) {
            case LEFT -> anchor;
            case RIGHT -> anchor - width;
            case CENTER -> anchor - width / 2;
        };
    }

    private Float getDefaultXOffset(TextLineContent.Alignment alignment) {
        return switch (alignment) {
            case LEFT -> margin;
            case RIGHT -> pageSize.getWidth() - margin;
            case CENTER -> pageSize.getWidth() / 2;
        };
    }

    /**
     * @param newY   where the next line starts
     * @param lowest the lowest point the content reaches: below the footer margin, it goes to a new page
     */
    private float addContentToPage(LineContent content, float newY, float lowest, DocumentContent documentContent, boolean replace) {
        PageContent currentPage = documentContent.getPages().get(pageIdx);
        if (lowest < footerMargin) {
            // start a new page
            PageContent nextPage = new PageContent();
            documentContent.getPages().add(nextPage);
            pageIdx++;

            // move all remaining lines from the current index to next page
            nextPage.getLines().addAll(currentPage.getLines().subList(lineIdx, currentPage.getLines().size()));
            currentPage.setLines(currentPage.getLines().subList(0, lineIdx));

            newY = pageSize.getHeight() - margin;
            content.setY(newY);
            if (!content.isDoNotScroll()) {
                newY -= content.getHeight() - content.getOverhang();
            }
            lineIdx = 0;

            currentPage = nextPage;
        }

        if (replace) {
            currentPage.getLines().set(lineIdx, content);
        } else {
            if (lineIdx < currentPage.getLines().size()) {
                currentPage.getLines().add(lineIdx, content);
            } else {
                currentPage.getLines().add(content);
            }
        }

        lineIdx++;
        return newY;
    }

    public void generatePdfDocument(OutputStream outStream) throws IOException {
        boolean firstPage = true;
        for (DocumentContent content : contents) {
            for (PageContent page : content.getPages()) {
                PDPage pdfPage = new PDPage(pageSize);
                document.addPage(pdfPage);

                if (firstPage) {
                    PDDocumentInformation info = new PDDocumentInformation();
                    info.setTitle(content.getTitle());
                    info.setAuthor(content.getAuthor());
                    if (content.getCreationDate() != null) {
                        Calendar cal = Calendar.getInstance();
                        cal.setTime(content.getCreationDate());
                        info.setCreationDate(cal);
                    }
                    document.setDocumentInformation(info);
                    firstPage = false;
                }

                try (PDPageContentStream cs = new PDPageContentStream(document, pdfPage, PDPageContentStream.AppendMode.APPEND, true, true)) {
                    for (LineContent line : page.getLines()) {
                        if (line instanceof TextLineContent textContent && textContent.getText() != null && !textContent.getText().isBlank()) {
                            cs.beginText();
                            cs.setFont(getFont(textContent.getFont()), textContent.getFontSize());
                            cs.newLineAtOffset(textContent.getX(), textContent.getY() - textContent.getFontSize());
                            LOG.debug("showText \"{}\" at ({}, {})", textContent.getText(), textContent.getX(), textContent.getY() - textContent.getFontSize());
                            cs.showText(textContent.getText());
                            cs.endText();

                            if (LOG.isTraceEnabled()) {
                                cs.addRect(line.getX(), line.getY() - textContent.getFontSize(), getWidth(textContent.getFont(), textContent.getText(), textContent.getFontSize()), textContent.getFontSize());
                                cs.stroke();
                            }

                        } else if (line instanceof ImageContent image) {
                            PDImageXObject pdfImage = PDImageXObject.createFromByteArray(document, image.getData(), image.getName());
                            float scale = image.getHeight() / pdfImage.getHeight();
                            float imgWidth = pdfImage.getWidth() * scale;
                            float imgHeight = image.getHeight();
                            if (image.getMaxWidth() != null && imgWidth > image.getMaxWidth()) {
                                imgWidth = image.getMaxWidth();
                                scale = image.getMaxWidth() / pdfImage.getWidth();
                                imgHeight = pdfImage.getHeight() * scale;
                            }
                            float x = alignedX(image.getAlignment(), image.getXOffset(), imgWidth);
                            LOG.debug("drawImage {} at ({}, {}) size {} x {}", image.getName(), x, image.getY() - imgHeight, imgWidth, imgHeight);
                            cs.drawImage(pdfImage, x, image.getY() - imgHeight, imgWidth, imgHeight);
                            if (image.getBorderColour() != null) {
                                cs.saveGraphicsState();
                                cs.setStrokingColor(image.getBorderColour());
                                cs.setLineWidth(image.getBorderWidth());
                                cs.addRect(x, image.getY() - imgHeight, imgWidth, imgHeight);
                                cs.stroke();
                                cs.restoreGraphicsState();
                            }

                            if (LOG.isTraceEnabled()) {
                                cs.addRect(x, line.getY() - imgHeight, imgWidth, imgHeight);
                                cs.stroke();
                            }

                        } else if (line instanceof RichTextLine richLine) {
                            drawRichTextLine(cs, pdfPage, richLine);

                        } else if (line instanceof RuleContent rule) {
                            float left = Optional.ofNullable(rule.getXOffset()).orElse(margin);
                            float y = rule.getY() - rule.getHeight() / 2;
                            cs.saveGraphicsState();
                            cs.setStrokingColor(Optional.ofNullable(rule.getColour()).orElse(Color.BLACK));
                            cs.setLineWidth(rule.getLineWidth());
                            cs.moveTo(left, y);
                            cs.lineTo(pageSize.getWidth() - margin, y);
                            cs.stroke();
                            cs.restoreGraphicsState();

                        } else if (line instanceof QrCodeContent qrCode) {
                            drawQrCode(cs, qrCode);

                        } else if (line instanceof DottedLineContent dots) {
                            // round dots: zero-length dashes with round caps, two diameters apart
                            float y = dots.getY() - dots.getHeight() / 4;
                            cs.saveGraphicsState();
                            cs.setStrokingColor(dots.getColour());
                            cs.setLineWidth(dots.getLineWidth());
                            cs.setLineCapStyle(1);
                            cs.setLineDashPattern(new float[]{0, dots.getLineWidth() * 2}, 0);
                            cs.moveTo(margin + dots.getLineWidth() / 2, y);
                            cs.lineTo(pageSize.getWidth() - margin, y);
                            cs.stroke();
                            cs.restoreGraphicsState();

                        } else if (line instanceof FillRectangleContent rect) {
                            cs.setNonStrokingColor(rect.getColour());
                            float x = margin;
                            float y = rect.getY() - rect.getHeight() - rect.getHeight() / 4;
                            float width = pageSize.getWidth() - margin * 2;
                            float height = rect.getHeight();
                            cs.addRect(x, y, width, height);
                            cs.fill();
                            cs.setNonStrokingColor(Color.BLACK);

                            if (LOG.isTraceEnabled()) {
                                cs.addRect(x, y, width, height);
                                cs.stroke();
                            }
                        }
                    }
                    addPageFooter(cs);
                }
            }
        }

        document.save(outStream);
        LOG.debug("PDF created");
    }

    /**
     * The segments of a rich text line: the text, an underline below the baseline, a strikethrough at about half the
     * height of a lower-case letter, and a link annotation over linked text.
     */
    private void drawRichTextLine(PDPageContentStream cs, PDPage pdfPage, RichTextLine line) throws IOException {
        int size = line.getFontSize();
        float baseline = line.getY() - size;
        for (RichTextLine.Segment segment : line.getSegments()) {
            float x = line.getX() + segment.x();
            if (!segment.text().isBlank()) {
                cs.beginText();
                cs.setFont(getFont(segment.font()), size);
                cs.newLineAtOffset(x, baseline);
                LOG.debug("showText \"{}\" at ({}, {})", segment.text(), x, baseline);
                cs.showText(segment.text());
                cs.endText();
            }
            boolean underline = segment.styles().contains(TextStyle.UNDERLINE);
            boolean strike = segment.styles().contains(TextStyle.STRIKETHROUGH);
            if (underline || strike) {
                cs.saveGraphicsState();
                cs.setStrokingColor(Color.BLACK);
                cs.setLineWidth(size * 0.06f);
                if (underline) {
                    cs.moveTo(x, baseline - size * 0.12f);
                    cs.lineTo(x + segment.width(), baseline - size * 0.12f);
                }
                if (strike) {
                    cs.moveTo(x, baseline + size * 0.28f);
                    cs.lineTo(x + segment.width(), baseline + size * 0.28f);
                }
                cs.stroke();
                cs.restoreGraphicsState();
            }
            if (segment.link() != null && !segment.text().isBlank()) {
                PDAnnotationLink link = new PDAnnotationLink();
                link.setRectangle(new PDRectangle(x, baseline - size * 0.25f, segment.width(), size * 1.15f));
                PDBorderStyleDictionary border = new PDBorderStyleDictionary();
                border.setWidth(0);
                link.setBorderStyle(border);
                PDActionURI action = new PDActionURI();
                action.setURI(segment.link());
                link.setAction(action);
                pdfPage.getAnnotations().add(link);
            }
        }
    }

    /** The dark modules as one filled path, a rectangle per run of dark modules in a row. */
    private void drawQrCode(PDPageContentStream cs, QrCodeContent qrCode) throws IOException {
        float size = qrCode.getSize();
        float left = alignedX(qrCode.getAlignment(), qrCode.getXOffset(), size);
        float top = qrCode.getY();
        int modules = qrCode.getModules();
        float module = size / modules;
        LOG.debug("drawQrCode \"{}\" at ({}, {}) size {}, {} modules", qrCode.getText(), left, top - size, size, modules);
        cs.setNonStrokingColor(Color.BLACK);
        for (int row = 0; row < modules; row++) {
            int col = 0;
            while (col < modules) {
                if (!qrCode.isDark(col, row)) {
                    col++;
                    continue;
                }
                int start = col;
                while (col < modules && qrCode.isDark(col, row)) {
                    col++;
                }
                cs.addRect(left + start * module, top - (row + 1) * module, (col - start) * module, module);
            }
        }
        cs.fill();
    }

    private void addPageFooter(PDPageContentStream contentStream) throws IOException {
        if (footer == null) {
            return;
        }
        float y = margin / 2f;

        if (footer.prefix() != null || footer.brand() != null) {
            contentStream.beginText();
            contentStream.newLineAtOffset(margin, y);
            if (footer.prefix() != null) {
                contentStream.setFont(getFont(fontSet.normal()), 8);
                contentStream.showText(printable(fontSet.normal(), footer.prefix()));
            }
            if (footer.brand() != null) {
                contentStream.setFont(getFont(fontSet.italic()), 8);
                contentStream.setNonStrokingColor(Optional.ofNullable(footer.brandColour()).orElse(Color.BLACK));
                contentStream.showText(printable(fontSet.italic(), footer.brand()));
            }
            contentStream.endText();
        }

        if (footer.rightText() != null) {
            String rightText = printable(fontSet.normal(), footer.rightText());
            contentStream.beginText();
            contentStream.newLineAtOffset(getDefaultXOffset(TextLineContent.Alignment.RIGHT) - getWidth(fontSet.normal(), rightText, 8), y);
            contentStream.setFont(getFont(fontSet.normal()), 8);
            contentStream.setNonStrokingColor(Color.BLACK);
            contentStream.showText(rightText);
            contentStream.endText();
        }
    }

    /**
     * {@code text} as it can be drawn on one line in the font: composed (Unicode NFC, so a letter followed by a
     * combining accent becomes the accented letter, which the fonts have), tabs become spaces, other control characters
     * (such as a stray carriage return) are dropped, and characters the font has no glyph for (an emoji, a script it
     * does not cover) become {@value #MISSING_GLYPH}, instead of PDFBox failing the whole document.
     */
    private String printable(PdfFont font, String text) {
        if (text == null) {
            return null;
        }
        String composed = Normalizer.normalize(text, Normalizer.Form.NFC);
        StringBuilder sb = new StringBuilder(composed.length());
        composed.codePoints().forEach(cp -> {
            if (cp == '\t') {
                sb.append(' ');
            } else if (Character.isISOControl(cp)) {
                // dropped
            } else if (hasGlyph(font, cp)) {
                sb.appendCodePoint(cp);
            } else {
                sb.append(MISSING_GLYPH);
            }
        });
        return sb.toString();
    }

    private boolean hasGlyph(PdfFont font, int codePoint) {
        return glyphsByFont.computeIfAbsent(font, f -> new HashMap<>()).computeIfAbsent(codePoint, cp -> {
            try {
                getFont(font).encode(new String(Character.toChars(cp)));
                return true;
            } catch (IllegalArgumentException | IOException e) {
                LOG.warn("no glyph for U+{} in {}, printed as \"{}\"", String.format("%04X", cp), font, MISSING_GLYPH);
                return false;
            }
        });
    }

    /** Width of {@code text} in points. */
    public float getWidth(PdfFont font, String text, int fontSize) throws IOException {
        return getFont(font).getStringWidth(text) / 1000f * (float) fontSize;
    }

    private PDFont getFont(PdfFont font) {
        return fonts.computeIfAbsent(font, f -> PdfFont.loadUnchecked(f, document));
    }

    @Override
    public void close() throws IOException {
        document.close();
    }
}
