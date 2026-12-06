/*
 * Copyright (C) 2025 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.jvm.test.file.image;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;

/**
 * The width and height an encoded image declares, read from its header without decoding it.
 *
 * <p>
 * For a test asserting that a rendition has the size its variant names. The JDK decodes neither WebP nor
 * AVIF, and decoding is not the question anyway: every format this reads states its dimensions in a fixed
 * place near the start — the PNG {@code IHDR} chunk, the JPEG start-of-frame segment, the WebP
 * {@code VP8}, {@code VP8L} or {@code VP8X} chunk, and the AVIF {@code ispe} property.
 * </p>
 *
 * {@snippet :
 *
 * ImageDimensions small = ImageDimensions.of(renditionBytes);
 *
 * assertThat(small).isEqualTo(new ImageDimensions(144, 144));
 * }
 *
 * @param  width  the width in pixels.
 * @param  height the height in pixels.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
public record ImageDimensions(int width, int height) {

    /** The eight bytes every PNG file starts with. */
    private static final byte[] PNG_SIGNATURE = {
        (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'
    };

    /** Where a PNG states its width, inside its first chunk, {@code IHDR}. */
    private static final int PNG_WIDTH_AT = 16;

    /** Where a PNG states its height. */
    private static final int PNG_HEIGHT_AT = 20;

    /** The marker every JPEG file starts with. */
    private static final int JPEG_START = 0xFFD8;

    /** The byte opening every JPEG marker. */
    private static final int MARKER_PREFIX = 0xFF;

    /** The first start-of-frame marker. */
    private static final int FIRST_FRAME_MARKER = 0xC0;

    /** The last start-of-frame marker. */
    private static final int LAST_FRAME_MARKER = 0xCF;

    /** The marker in the start-of-frame range that defines Huffman tables instead. */
    private static final int HUFFMAN_TABLES = 0xC4;

    /** The marker in the start-of-frame range reserved for extensions. */
    private static final int EXTENSIONS = 0xC8;

    /** The marker in the start-of-frame range that defines arithmetic coding instead. */
    private static final int ARITHMETIC_CODING = 0xCC;

    /** Where a start-of-frame segment states the height, from its marker. */
    private static final int FRAME_HEIGHT_AT = 5;

    /** Where a start-of-frame segment states the width, from its marker. */
    private static final int FRAME_WIDTH_AT = 7;

    /** The length of a JPEG marker. */
    private static final int MARKER_LENGTH = 2;

    /** The container a WebP file is held in. */
    private static final String RIFF = "RIFF";

    /** The form of a WebP container. */
    private static final String WEBP = "WEBP";

    /** Where a WebP container names its form. */
    private static final int WEBP_FORM_AT = 8;

    /** Where a WebP file names its first chunk. */
    private static final int WEBP_CHUNK_AT = 12;

    /** Where a lossy WebP frame states its width. */
    private static final int VP8_WIDTH_AT = 26;

    /** Where a lossy WebP frame states its height. */
    private static final int VP8_HEIGHT_AT = 28;

    /** The bits of a lossy WebP dimension that carry it, the rest being its scale. */
    private static final int VP8_DIMENSION_BITS = 0x3FFF;

    /** Where a lossless WebP packs both dimensions, less one. */
    private static final int VP8L_DIMENSIONS_AT = 21;

    /** The width of each packed lossless dimension, in bits. */
    private static final int VP8L_DIMENSION_WIDTH = 14;

    /** Where an extended WebP states its canvas width, less one, in three bytes. */
    private static final int VP8X_WIDTH_AT = 24;

    /** Where an extended WebP states its canvas height, less one, in three bytes. */
    private static final int VP8X_HEIGHT_AT = 27;

    /** The mask of a three-byte little-endian number read as an int. */
    private static final int THREE_BYTES = 0xFFFFFF;

    /** Where an ISO media file names its first box type. */
    private static final int FTYP_AT = 4;

    /** The first box of an ISO media file. */
    private static final String FTYP = "ftyp";

    /** The property box holding an AVIF image's dimensions. */
    private static final byte[] ISPE = "ispe".getBytes(StandardCharsets.US_ASCII);

    /** How far past the {@code ispe} type its width is, after the version and flags. */
    private static final int ISPE_WIDTH_OFFSET = 8;

    /** The length of a four-character code. */
    private static final int FOUR_CC = 4;

    /**
     * Reads the dimensions an encoded PNG, JPEG, WebP or AVIF image declares.
     *
     * @param  image                    the encoded image.
     * @return                          its dimensions.
     * @throws IllegalArgumentException when the bytes are none of those formats.
     */
    public static ImageDimensions of(final byte[] image) {

        return png(image).or(() -> jpeg(image))
            .or(() -> webp(image))
            .or(() -> avif(image))
            .orElseThrow(() -> new IllegalArgumentException("Not a PNG, JPEG, WebP or AVIF image: "
                + image.length
                + " bytes starting "
                + Arrays.toString(Arrays.copyOf(image, Math.min(image.length, FOUR_CC)))));
    }

    private static Optional<ImageDimensions> png(final byte[] image) {

        if (!Arrays.equals(Arrays.copyOf(image, PNG_SIGNATURE.length), PNG_SIGNATURE)) {

            return Optional.empty();
        }
        final ByteBuffer bytes = ByteBuffer.wrap(image);

        return Optional.of(new ImageDimensions(bytes.getInt(PNG_WIDTH_AT), bytes.getInt(PNG_HEIGHT_AT)));
    }

    private static Optional<ImageDimensions> jpeg(final byte[] image) {

        final ByteBuffer bytes = ByteBuffer.wrap(image);

        if (image.length < MARKER_LENGTH || Short.toUnsignedInt(bytes.getShort(0)) != JPEG_START) {

            return Optional.empty();
        }
        int at = MARKER_LENGTH;

        while (at + FRAME_WIDTH_AT + MARKER_LENGTH <= image.length && Byte.toUnsignedInt(image[at]) == MARKER_PREFIX) {

            final int marker = Byte.toUnsignedInt(image[at + 1]);

            if (isStartOfFrame(marker)) {

                return Optional.of(frameAt(bytes, at));
            }
            at += MARKER_LENGTH + Short.toUnsignedInt(bytes.getShort(at + MARKER_LENGTH));
        }

        return Optional.empty();
    }

    private static ImageDimensions frameAt(final ByteBuffer bytes, final int at) {

        return new ImageDimensions(Short.toUnsignedInt(bytes.getShort(at + FRAME_WIDTH_AT)),
            Short.toUnsignedInt(bytes.getShort(at + FRAME_HEIGHT_AT)));
    }

    private static boolean isStartOfFrame(final int marker) {

        return marker >= FIRST_FRAME_MARKER
            && marker <= LAST_FRAME_MARKER
            && marker != HUFFMAN_TABLES
            && marker != EXTENSIONS
            && marker != ARITHMETIC_CODING;
    }

    private static Optional<ImageDimensions> webp(final byte[] image) {

        if (image.length <= VP8X_HEIGHT_AT + FOUR_CC
            || !RIFF.equals(fourCc(image, 0))
            || !WEBP.equals(fourCc(image, WEBP_FORM_AT))) {

            return Optional.empty();
        }
        final ByteBuffer bytes = ByteBuffer.wrap(image).order(ByteOrder.LITTLE_ENDIAN);

        return switch (fourCc(image, WEBP_CHUNK_AT)) {

            case "VP8 " -> Optional.of(new ImageDimensions(bytes.getShort(VP8_WIDTH_AT) & VP8_DIMENSION_BITS,
                bytes.getShort(VP8_HEIGHT_AT) & VP8_DIMENSION_BITS));
            case "VP8L" -> {

                final int packed = bytes.getInt(VP8L_DIMENSIONS_AT);

                yield Optional.of(new ImageDimensions((packed & VP8_DIMENSION_BITS) + 1,
                    ((packed >>> VP8L_DIMENSION_WIDTH) & VP8_DIMENSION_BITS) + 1));
            }
            case "VP8X" -> Optional.of(new ImageDimensions((bytes.getInt(VP8X_WIDTH_AT) & THREE_BYTES) + 1,
                (bytes.getInt(VP8X_HEIGHT_AT) & THREE_BYTES) + 1));
            default -> Optional.empty();
        };
    }

    private static Optional<ImageDimensions> avif(final byte[] image) {

        if (image.length <= FTYP_AT + FOUR_CC || !FTYP.equals(fourCc(image, FTYP_AT))) {

            return Optional.empty();
        }
        final int at = indexOf(image, ISPE);

        if (at < 0 || at + ISPE_WIDTH_OFFSET + Integer.BYTES * 2 > image.length) {

            return Optional.empty();
        }
        final ByteBuffer bytes = ByteBuffer.wrap(image);

        return Optional.of(new ImageDimensions(bytes.getInt(at + ISPE_WIDTH_OFFSET),
            bytes.getInt(at + ISPE_WIDTH_OFFSET + Integer.BYTES)));
    }

    private static String fourCc(final byte[] image, final int at) {

        return new String(image, at, FOUR_CC, StandardCharsets.US_ASCII);
    }

    private static int indexOf(final byte[] image, final byte[] sought) {

        for (int at = 0; at + sought.length <= image.length; at++) {

            if (Arrays.equals(image, at, at + sought.length, sought, 0, sought.length)) {

                return at;
            }
        }

        return -1;
    }
}
