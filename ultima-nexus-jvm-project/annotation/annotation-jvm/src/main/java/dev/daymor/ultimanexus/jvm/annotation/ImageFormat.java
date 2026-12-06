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

package dev.daymor.ultimanexus.jvm.annotation;

/**
 * The format the renditions of an {@link ImageRenditions image attachment} are encoded in.
 *
 * <p>
 * Each format carries the file extension its renditions are named with and the media type they are
 * served as. The name of one rendition is its size followed by that extension — {@code 144.webp} — and
 * {@link #variantName(int)} is the one place that rule is written: the generated code, the typed client
 * and the rendering backend all derive the name from it, so a screen asking for {@code 144.webp} asks for
 * exactly what was stored.
 * </p>
 *
 * {@snippet :
 * @StoreFile(name = "coverRendition", derivedFrom = "cover",
 *     image = @ImageRenditions(aspect = "1:1", sizes = {144, 512}, format = ImageFormat.WEBP))
 * }
 *
 * @author Malcolm Rozé
 * @see    ImageRenditions
 * @since  0.9.0
 */
public enum ImageFormat {

    /**
     * WebP, lossy — the default: every current browser and platform displays it, and it is markedly
     * smaller than JPEG at the same visible quality.
     */
    WEBP("webp", "image/webp"),

    /**
     * JPEG, for a consumer that cannot display WebP.
     */
    JPEG("jpg", "image/jpeg"),

    /**
     * PNG, lossless: for drawings, logos and screenshots whose sharp edges a lossy format smears. The
     * quality setting does not apply.
     */
    PNG("png", "image/png"),

    /**
     * AVIF, smaller again than WebP at the same quality and slower to encode.
     */
    AVIF("avif", "image/avif");

    /** The separator between a rendition's size and its extension. */
    private static final char EXTENSION_SEPARATOR = '.';

    /** The file extension renditions in this format are named with. */
    private final String fileExtension;

    /** The media type renditions in this format are served as. */
    private final String contentType;

    ImageFormat(final String fileExtension, final String contentType) {

        this.fileExtension = fileExtension;
        this.contentType = contentType;
    }

    /**
     * The file extension renditions in this format are named with, without its dot.
     *
     * {@snippet :
     *
     * String extension = ImageFormat.JPEG.extension(); // "jpg"
     * }
     *
     * @return the extension, such as {@code webp}.
     */
    public String extension() {

        return fileExtension;
    }

    /**
     * The media type renditions in this format are served as.
     *
     * {@snippet :
     *
     * String type = ImageFormat.WEBP.mediaType(); // "image/webp"
     * }
     *
     * @return the media type, such as {@code image/webp}.
     */
    public String mediaType() {

        return contentType;
    }

    /**
     * The name of the rendition of the given size, which is also the variant it is read by.
     *
     * <p>
     * Named by its size rather than by the screen it serves, so a stored rendition keeps its address when
     * a screen moves from one size to another.
     * </p>
     *
     * {@snippet :
     *
     * // GET /api/tracks/{id}/coverRendition/variants/144.webp
     * String variant = ImageFormat.WEBP.variantName(144);
     * }
     *
     * @param  size the rendition's size in pixels.
     * @return      the name, such as {@code 144.webp}.
     */
    public String variantName(final int size) {

        return String.valueOf(size) + EXTENSION_SEPARATOR + fileExtension;
    }
}
