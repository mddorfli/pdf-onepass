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
import io.nayuki.qrcodegen.DataTooLongException;
import io.nayuki.qrcodegen.QrCode;

/**
 * A QR code of a text (such as a link), drawn as a black square of {@code size} by {@code size} points in vector
 * graphics, so it stays sharp at any zoom and in print. It is encoded with at least medium error correction (about 15%
 * of the code may be damaged), and higher where that does not make the code larger.
 * <p>
 * The square has no border: scanners need a light quiet zone of four modules (code squares) around it, so leave that
 * much space between the code and anything else on the page. The fewer characters the text has, the larger the
 * modules at a given size and the easier the code is to scan.
 *
 * @author Marco Dorfliger
 */
public class QrCodeContent extends LineContent {

    private final String text;
    private final QrCode code;
    private final Alignment alignment;
    private final Float xOffset;

    /**
     * @param text      what the code encodes, e.g. a URL
     * @param size      width and height in points
     * @param alignment which edge of the code (or its centre) is at {@code xOffset}
     * @param xOffset   anchor of the alignment (left edge, right edge or centre); null = page margin or centre
     * @throws IllegalArgumentException if the text is too long for a QR code
     */
    public QrCodeContent(String text, float size, Alignment alignment, Float xOffset, boolean doNotScroll, boolean bottomPadded) {
        super(doNotScroll, size, bottomPadded);
        this.text = text;
        this.alignment = alignment;
        this.xOffset = xOffset;
        try {
            code = QrCode.encodeText(text, QrCode.Ecc.MEDIUM);
        } catch (DataTooLongException e) {
            throw new IllegalArgumentException("Text too long for a QR code: " + text.length() + " characters", e);
        }
    }

    public String getText() {
        return text;
    }

    /** width and height in points */
    public float getSize() {
        return height;
    }

    public Alignment getAlignment() {
        return alignment;
    }

    public Float getXOffset() {
        return xOffset;
    }

    /** modules per side */
    public int getModules() {
        return code.size;
    }

    /** whether the module at column {@code x}, row {@code y} (from the top left) is dark */
    public boolean isDark(int x, int y) {
        return code.getModule(x, y);
    }
}
