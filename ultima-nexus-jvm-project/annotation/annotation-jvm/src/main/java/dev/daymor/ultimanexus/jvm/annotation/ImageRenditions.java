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

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Renders a derived attachment's files as resized copies of the image stored in its source.
 *
 * <p>
 * Written as the {@link StoreFile#image() image} member of a derived {@link StoreFile}, in place of a
 * hand-written {@link StoreFile#derivation() derivation}. Whenever an image is stored in the source
 * attachment, it is decoded — bytes that are not a decodable image refuse the upload with
 * {@code 415 Unsupported Media Type}, and nothing is kept — then, for each of {@link #sizes()}, cropped
 * to {@link #aspect()}, scaled, stripped of its metadata (a phone photo records where it was taken) and
 * encoded in {@link #format()}. Each rendition is read by its name, the size and the format's extension,
 * at {@code GET …/{id}/<name>/variants/144.webp}; the generated renditions class publishes those names as
 * constants, so a screen or a test never spells them out.
 * </p>
 *
 * <p>
 * A size is the length of the rendition's longer side in pixels — its side, for a square — so
 * {@code sizes = {144, 512}} with {@code aspect = "16:9"} renders {@code 144×81} and {@code 512×288}.
 * Every rendition has exactly that size: a smaller source is enlarged, so a screen can rely on the
 * dimensions a variant names.
 * </p>
 *
 * <p>
 * The source attachment must accept raster images only — every content type it declares a concrete
 * {@code image/…} type other than {@code image/svg+xml}, which is a drawing rather than pixels — and, as
 * for any derived attachment, hold one file and declare its maximum size. The processor rejects a
 * declaration that breaks any of these rules, and a malformed aspect or an empty, repeated or
 * non-positive size.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @StoreFile(name = "cover", contentTypes = {
 *     "image/png", "image/jpeg", "image/webp"
 * }, maxSize = "20MB", single = true)
 * @StoreFile(name = "coverRendition", derivedFrom = "cover", image = @ImageRenditions(aspect = "1:1", sizes = {
 *     144, 512, 840
 * }))
 * public record Album(@Nullable UUID id, String title) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    StoreFile
 * @see    ImageFormat
 * @since  0.9.0
 */
@Target({})
@Retention(RetentionPolicy.CLASS)
public @interface ImageRenditions {

    /**
     * The quality renditions are encoded at unless another is declared.
     *
     * <p>
     * Above the encoders' own defaults of about 75, which band flat skies and gradients in a photograph
     * seen large, and below the high eighties, past which the file grows faster than anything gained.
     * </p>
     */
    int DEFAULT_QUALITY = 82;

    /**
     * The form an {@link #aspect()} is written in: the width, a colon, the height, each a positive whole
     * number of at most five digits.
     */
    String ASPECT_PATTERN = "[1-9][0-9]{0,4}:[1-9][0-9]{0,4}";

    /**
     * The shape every rendition is cropped to, as {@code width:height}, or empty to keep the source's.
     *
     * <p>
     * A source of another shape loses equal parts of both its sides to the centred crop, never its middle
     * and never its proportions: {@code "1:1"} cuts the largest centred square from a photograph.
     * </p>
     *
     * @return the aspect ratio, such as {@code 1:1} or {@code 16:9}; empty to keep the source's shape.
     */
    String aspect() default "";

    /**
     * The sizes to render, each the length of the rendition's longer side in pixels.
     *
     * <p>
     * One rendition is stored per size, named {@code <size>.<extension>}. The sizes are distinct and
     * positive.
     * </p>
     *
     * @return the sizes, in the order the renditions are listed.
     */
    int[] sizes();

    /**
     * The format every rendition is encoded in.
     *
     * @return the format; {@link ImageFormat#WEBP} unless declared.
     */
    ImageFormat format() default ImageFormat.WEBP;

    /**
     * The encoding quality, from {@code 1} (smallest) to {@code 100} (best).
     *
     * <p>
     * Ignored by {@link ImageFormat#PNG}, which is lossless.
     * </p>
     *
     * @return the quality; {@link #DEFAULT_QUALITY} unless declared.
     */
    int quality() default DEFAULT_QUALITY;
}
