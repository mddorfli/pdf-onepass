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
 * A paragraph of a {@link RichTextContent}: styled runs, wrapped as one block. With a label it is a list item: the
 * label (such as "•" or "3.") stands in the indent, right-aligned, and every line of the item starts at the indent
 * (a hanging indent). A paragraph without runs is an empty line.
 *
 * @param label the list item's label, or null for a plain paragraph
 * @author Marco Dorfliger
 */
public record RichParagraph(List<TextRun> runs, String label) {

    public RichParagraph {
        runs = runs == null ? List.of() : List.copyOf(runs);
    }

    /** a plain paragraph */
    public static RichParagraph of(TextRun... runs) {
        return new RichParagraph(List.of(runs), null);
    }

    /** a list item with the given label (e.g. "•" or "3.") */
    public static RichParagraph item(String label, TextRun... runs) {
        return new RichParagraph(List.of(runs), label);
    }

    /** an empty line */
    public static RichParagraph empty() {
        return new RichParagraph(List.of(), null);
    }

    public boolean isEmpty() {
        return runs.stream().allMatch(r -> r.text().isEmpty());
    }
}
