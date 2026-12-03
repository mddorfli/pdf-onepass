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

import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * A piece of text in one style, part of a {@link RichParagraph}. A line break ("\n", "\r\n", ...) inside the text
 * starts a new line within the paragraph.
 *
 * @param styles the styles; empty = normal text
 * @param link   a URI the text links to (a link annotation in the PDF), or null
 * @author Marco Dorfliger
 */
public record TextRun(String text, Set<TextStyle> styles, String link) {

    public TextRun {
        Objects.requireNonNull(text, "text");
        styles = styles == null || styles.isEmpty() ? Collections.emptySet()
                : Collections.unmodifiableSet(EnumSet.copyOf(styles));
    }

    /** Text in the given styles (none = normal), without a link. */
    public static TextRun of(String text, TextStyle... styles) {
        return new TextRun(text, styles.length == 0 ? Set.of() : EnumSet.of(styles[0], styles), null);
    }

    public boolean has(TextStyle style) {
        return styles.contains(style);
    }

    /** the font of the set for this run's bold and italic styles */
    PdfFont font(FontSet fontSet) {
        boolean bold = has(TextStyle.BOLD);
        boolean italic = has(TextStyle.ITALIC);
        return bold && italic ? fontSet.boldItalic() : bold ? fontSet.bold() : italic ? fontSet.italic() : fontSet.normal();
    }
}
