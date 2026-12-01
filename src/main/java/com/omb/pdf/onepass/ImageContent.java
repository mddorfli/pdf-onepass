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

import com.omb.pdf.onepass.TextLineContent.Alignment;

import java.awt.Color;

/**
 * An image (PNG, JPEG, ...), scaled to {@code height} and at most {@code maxWidth} wide; centred on the page unless
 * placed with an alignment and x offset.
 *
 * @author Marco Dorfliger
 */
public class ImageContent extends LineContent {

    private final String name;
    private final byte[] data;
    private final Float maxWidth;
    private final Alignment alignment;
    private final Float xOffset;
    private Color borderColour;
    private float borderWidth;

    /** An image centred on the page. */
    public ImageContent(byte[] data, Float maxWidth, float height, String name, boolean doNotScroll, boolean bottomPadded) {
        this(data, maxWidth, height, name, Alignment.CENTER, null, doNotScroll, bottomPadded);
    }

    /**
     * @param alignment which edge of the image (or its centre) is at {@code xOffset}
     * @param xOffset   anchor of the alignment (left edge, right edge or centre); null = page margin or centre
     */
    public ImageContent(byte[] data, Float maxWidth, float height, String name, Alignment alignment, Float xOffset,
                        boolean doNotScroll, boolean bottomPadded) {
        super(doNotScroll, height, bottomPadded);
        this.data = data;
        this.maxWidth = maxWidth;
        this.name = name;
        this.alignment = alignment;
        this.xOffset = xOffset;
    }

    public String getName() {
        return name;
    }

    public byte[] getData() {
        return data;
    }

    public Float getMaxWidth() {
        return maxWidth;
    }

    public Alignment getAlignment() {
        return alignment;
    }

    public Float getXOffset() {
        return xOffset;
    }

    /** the frame's colour; null = no frame */
    public Color getBorderColour() {
        return borderColour;
    }

    public float getBorderWidth() {
        return borderWidth;
    }

    /**
     * Frames the image with a line of {@code width} points, centred on its edge.
     *
     * @param colour null = no frame
     * @return this image
     */
    public ImageContent setBorder(Color colour, float width) {
        this.borderColour = colour;
        this.borderWidth = width;
        return this;
    }
}
