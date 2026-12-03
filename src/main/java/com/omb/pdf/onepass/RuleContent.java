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
 * A solid horizontal rule, in the middle of a line {@code height} high, from the left edge to the right margin.
 *
 * @author Marco Dorfliger
 */
public class RuleContent extends LineContent {

    private final Color colour;
    private final float lineWidth;
    private final Float xOffset;

    /**
     * @param lineWidth the rule's thickness in points
     * @param height    the space the rule takes
     * @param xOffset   the left end; null = the page margin
     */
    public RuleContent(Color colour, float lineWidth, float height, Float xOffset, boolean bottomPadded) {
        super(false, height, bottomPadded);
        this.colour = colour;
        this.lineWidth = lineWidth;
        this.xOffset = xOffset;
    }

    public Color getColour() {
        return colour;
    }

    public float getLineWidth() {
        return lineWidth;
    }

    public Float getXOffset() {
        return xOffset;
    }
}
