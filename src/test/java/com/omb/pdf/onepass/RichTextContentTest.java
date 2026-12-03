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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.interactive.action.PDActionURI;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotation;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.junit.jupiter.api.Test;

class RichTextContentTest {

    /** one printed line: its text, where its first glyph starts and where its last glyph ends */
    record PrintedLine(String text, float left, float right) {
    }

    private static byte[] generate(LineContent... lines) throws IOException {
        DocumentContent doc = new DocumentContent();
        PageContent page = new PageContent();
        for (LineContent line : lines) {
            page.appendLine(line);
        }
        doc.addPage(page);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (PdfGenerator generator = new PdfGenerator(List.of(doc), FontSet.SANS_SERIF, null)) {
            generator.setPageInfo(PDRectangle.A5, PdfGenerator.MARGIN, PdfGenerator.FOOTER, PdfGenerator.LINE_PADDING);
            generator.calculatePlacementAndExpandLines();
            generator.generatePdfDocument(out);
        }
        return out.toByteArray();
    }

    private static List<PrintedLine> lines(PDDocument document) throws IOException {
        List<PrintedLine> result = new ArrayList<>();
        PDFTextStripper stripper = new PDFTextStripper() {
            @Override
            protected void writeString(String text, List<TextPosition> positions) throws IOException {
                TextPosition first = positions.getFirst();
                TextPosition last = positions.getLast();
                result.add(new PrintedLine(text, first.getXDirAdj(), last.getXDirAdj() + last.getWidthDirAdj()));
                super.writeString(text, positions);
            }
        };
        stripper.setSortByPosition(true);
        stripper.getText(document);
        return result;
    }

    private static Set<String> fontNames(PDDocument document) throws IOException {
        var resources = document.getPage(0).getResources();
        Set<String> names = new java.util.HashSet<>();
        for (COSName name : resources.getFontNames()) {
            names.add(resources.getFont(name).getName());
        }
        return names;
    }

    @Test
    void mixedStylesInOneParagraphUseTheFontsOfTheSet() throws IOException {
        RichTextContent text = new RichTextContent(List.of(RichParagraph.of(
                TextRun.of("plain "), TextRun.of("bold", TextStyle.BOLD), TextRun.of(" "),
                TextRun.of("italic", TextStyle.ITALIC), TextRun.of(" "),
                TextRun.of("both", TextStyle.BOLD, TextStyle.ITALIC), TextRun.of(" "),
                TextRun.of("under", TextStyle.UNDERLINE), TextRun.of(" "),
                TextRun.of("struck", TextStyle.STRIKETHROUGH))), FontSet.SANS_SERIF, 10);

        try (PDDocument document = Loader.loadPDF(generate(text))) {
            assertEquals("plain bold italic both under struck", new PDFTextStripper().getText(document).strip());
            assertEquals(Set.of("Helvetica", "Helvetica-Bold", "Helvetica-Oblique", "Helvetica-BoldOblique"), fontNames(document));
        }
    }

    @Test
    void wrapsByMeasuredWidthWithinTheMarginsAndKeepsAWordTogetherAcrossStyles() throws IOException {
        List<TextRun> runs = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            // "WWWW" is far wider than the average character: wrapping by average width would overflow
            runs.add(TextRun.of("WWWW iii un"));
            runs.add(TextRun.of("der", TextStyle.BOLD));
            runs.add(TextRun.of("stand "));
        }
        RichTextContent text = new RichTextContent(List.of(new RichParagraph(runs, null)), FontSet.SANS_SERIF, 10);

        try (PDDocument document = Loader.loadPDF(generate(text))) {
            List<PrintedLine> lines = lines(document);
            assertTrue(lines.size() > 5, "wrapped: " + lines.size());
            float rightMargin = PDRectangle.A5.getWidth() - PdfGenerator.MARGIN;
            for (PrintedLine line : lines) {
                assertTrue(line.right() <= rightMargin + 0.5f, "within the margin: " + line);
                assertEquals(PdfGenerator.MARGIN, line.left(), 0.5f, "starts at the margin: " + line);
            }
            String all = new PDFTextStripper().getText(document);
            assertTrue(all.lines().noneMatch(l -> l.endsWith("un") || l.startsWith("der")), "one word: " + all);
        }
    }

    @Test
    void listItemsHaveTheirLabelInAHangingIndent() throws IOException {
        String longText = "Mix the flour with the butter until it looks like breadcrumbs, then add the sugar and the eggs.";
        RichTextContent text = new RichTextContent(List.of(
                RichParagraph.item("1.", TextRun.of(longText)),
                RichParagraph.item("10.", TextRun.of("Bake.")),
                RichParagraph.item("•", TextRun.of("Serve."))), FontSet.SANS_SERIF, 10);

        try (PDDocument document = Loader.loadPDF(generate(text))) {
            List<PrintedLine> lines = lines(document);
            float indent = PdfGenerator.MARGIN + text.getListIndent();
            PrintedLine first = lines.stream().filter(l -> l.text().startsWith("Mix")).findFirst().orElseThrow();
            assertEquals(indent, first.left(), 0.5f);
            List<PrintedLine> following = lines.stream()
                    .filter(l -> !l.text().startsWith("Mix") && !l.text().matches("1\\.|10\\.|•|Bake\\.|Serve\\.|"))
                    .collect(Collectors.toList());
            assertTrue(!following.isEmpty(), "the first item wraps: " + lines);
            following.forEach(l -> assertEquals(indent, l.left(), 0.5f, "hanging indent: " + l));
            PrintedLine one = lines.stream().filter(l -> l.text().equals("1.")).findFirst().orElseThrow();
            PrintedLine ten = lines.stream().filter(l -> l.text().equals("10.")).findFirst().orElseThrow();
            assertEquals(one.right(), ten.right(), 0.5f, "labels right-aligned");
            assertTrue(one.right() < indent, "label before the indent");
        }
    }

    @Test
    void lineBreaksEmptyParagraphsAndAWordWiderThanTheLine() throws IOException {
        RichTextContent text = new RichTextContent(List.of(
                RichParagraph.of(TextRun.of("first\nsecond")),
                RichParagraph.empty(),
                RichParagraph.of(TextRun.of("x".repeat(200)))), FontSet.SANS_SERIF, 10);

        try (PDDocument document = Loader.loadPDF(generate(text))) {
            List<String> lines = new PDFTextStripper().getText(document).lines().toList();
            assertEquals("first", lines.get(0));
            assertEquals("second", lines.get(1));
            assertTrue(lines.size() >= 4, "the long word is broken: " + lines);
            assertEquals(200, lines.stream().filter(l -> l.startsWith("x")).mapToInt(String::length).sum());
        }
    }

    @Test
    void linkedTextGetsALinkAnnotation() throws IOException {
        RichTextContent text = new RichTextContent(List.of(RichParagraph.of(TextRun.of("see "),
                new TextRun("the recipe", Set.of(TextStyle.UNDERLINE), "https://example.com/recipe/1"))), FontSet.SANS_SERIF, 10);

        try (PDDocument document = Loader.loadPDF(generate(text))) {
            List<PDAnnotation> annotations = document.getPage(0).getAnnotations();
            assertEquals(1, annotations.size());
            PDAnnotationLink link = (PDAnnotationLink) annotations.getFirst();
            assertEquals("https://example.com/recipe/1", ((PDActionURI) link.getAction()).getURI());
            assertTrue(link.getRectangle().getWidth() > 20, "over the words");
        }
    }

    @Test
    void withoutWrapEverythingIsOnOneLineAtTheOffset() throws IOException {
        RichTextContent note = new RichTextContent(List.of(RichParagraph.of(TextRun.of("softened\nat room"),
                TextRun.of(" temperature", TextStyle.ITALIC))), FontSet.SANS_SERIF, 10, 100f, false, false, false);

        try (PDDocument document = Loader.loadPDF(generate(note, new RuleContent(Color.GRAY, 1, 10, null, false)))) {
            List<PrintedLine> lines = lines(document);
            assertEquals(1, lines.size(), lines.toString());
            assertEquals("softened at room temperature", lines.getFirst().text());
            assertEquals(100f, lines.getFirst().left(), 0.5f);
        }
    }
}
