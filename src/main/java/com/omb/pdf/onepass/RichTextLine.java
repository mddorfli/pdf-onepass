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
import java.util.Set;

/**
 * One laid-out line of a {@link RichTextContent}, made by the generator: pieces of text, each in one font and style,
 * at an x position relative to the line's x.
 *
 * @author Marco Dorfliger
 */
final class RichTextLine extends LineContent {

    record Segment(String text, PdfFont font, Set<TextStyle> styles, String link, float x, float width) {
    }

    private final List<Segment> segments;
    private final int fontSize;

    RichTextLine(List<Segment> segments, int fontSize, boolean doNotScroll, boolean bottomPadded) {
        super(doNotScroll, fontSize, bottomPadded);
        this.segments = List.copyOf(segments);
        this.fontSize = fontSize;
    }

    List<Segment> getSegments() {
        return segments;
    }

    int getFontSize() {
        return fontSize;
    }
}
