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

import java.util.List;

/**
 * Left-aligned text in mixed styles: paragraphs of {@link TextRun}s (bold, italic, underline, strikethrough, links)
 * and list items with a hanging indent, in the fonts of one {@link FontSet} at one size. The generator wraps it by
 * the measured width of each word, keeping a word together even when its letters change style. A word wider than
 * the line is broken where it must.
 * <p>
 * Without {@code wrap}, everything is printed on one line (line breaks become spaces), e.g. in a table cell.
 *
 * @author Marco Dorfliger
 */
public class RichTextContent extends LineContent {

    private final List<RichParagraph> paragraphs;
    private final FontSet fontSet;
    private final int fontSize;
    private final Float xOffset;
    private final boolean wrap;
    private Float maxWidth;
    private Float listIndent;

    public RichTextContent(List<RichParagraph> paragraphs, FontSet fontSet, int fontSize) {
        this(paragraphs, fontSet, fontSize, null, true, false, true);
    }

    /**
     * @param xOffset the left edge; null = the page margin
     */
    public RichTextContent(List<RichParagraph> paragraphs, FontSet fontSet, int fontSize, Float xOffset, boolean wrap,
                           boolean doNotScroll, boolean bottomPadded) {
        super(doNotScroll, fontSize, bottomPadded);
        this.paragraphs = paragraphs == null ? List.of() : List.copyOf(paragraphs);
        this.fontSet = fontSet;
        this.fontSize = fontSize;
        this.xOffset = xOffset;
        this.wrap = wrap;
    }

    public List<RichParagraph> getParagraphs() {
        return paragraphs;
    }

    public FontSet getFontSet() {
        return fontSet;
    }

    public int getFontSize() {
        return fontSize;
    }

    public Float getXOffset() {
        return xOffset;
    }

    public boolean isWrap() {
        return wrap;
    }

    /** true if there is no text at all */
    public boolean isEmpty() {
        return paragraphs.stream().allMatch(RichParagraph::isEmpty);
    }

    /** the widest a line may be; null = from the left edge to the right margin */
    public Float getMaxWidth() {
        return maxWidth;
    }

    /** @return this text */
    public RichTextContent setMaxWidth(Float maxWidth) {
        this.maxWidth = maxWidth;
        return this;
    }

    /** where the lines of a list item start, from the left edge; default 1.8 times the font size */
    public float getListIndent() {
        return listIndent != null ? listIndent : fontSize * 1.8f;
    }

    /** @return this text */
    public RichTextContent setListIndent(Float listIndent) {
        this.listIndent = listIndent;
        return this;
    }
}
