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

import java.awt.Color;

/**
 * A dotted line across the page width (between the margins), at the top edge of where a
 * {@link FillRectangleContent} of the same {@code lineHeight} is drawn: e.g. as a fine rule between the rows of a
 * striped table. Created with {@code doNotScroll}, it takes no space of its own.
 *
 * @author Marco Dorfliger
 */
public class DottedLineContent extends LineContent {

    private final Color colour;
    private final float lineWidth;

    /**
     * @param lineWidth the dots' diameter in points; they are as far apart as two diameters
     */
    public DottedLineContent(Color colour, float lineWidth, float lineHeight, boolean doNotScroll) {
        super(doNotScroll, lineHeight, false);
        this.colour = colour;
        this.lineWidth = lineWidth;
    }

    public Color getColour() {
        return colour;
    }

    public float getLineWidth() {
        return lineWidth;
    }
}
