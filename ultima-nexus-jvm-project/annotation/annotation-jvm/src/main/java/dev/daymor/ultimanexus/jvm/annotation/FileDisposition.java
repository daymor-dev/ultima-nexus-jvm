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
 * How a downloaded attachment is presented to the client, emitted as the
 * {@code Content-Disposition} header of a {@link StoreFile} download.
 *
 * <p>
 * The header decides whether a browser renders the bytes or saves them. A
 * scanned invoice should be saved; an audio track, a video, or a cover image
 * should play or render in place, and a URL that downloads instead of playing
 * cannot be used in an {@code <audio>} element or opened for a quick check.
 * Since the right answer follows from what the file <em>is</em>,
 * {@link #AUTO} decides per file from its stored content type, and the two
 * explicit values override that for a store whose content types are unreliable
 * or whose intent differs.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @StoreFile(disposition = FileDisposition.INLINE)
 * public record Track(@Nullable UUID id, @NotBlank String title) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    StoreFile
 * @since  0.9.0
 */
public enum FileDisposition {

    /**
     * Chooses per file from its stored content type — {@link #INLINE} for
     * audio, video, images, PDFs and plain text, {@link #ATTACHMENT} for
     * everything else.
     *
     * <p>
     * The default, and correct for almost every store: it renders what
     * browsers can render and downloads what they cannot.
     * </p>
     */
    AUTO,

    /**
     * Always renders in place, whatever the content type.
     */
    INLINE,

    /**
     * Always downloads as a saved file, whatever the content type.
     */
    ATTACHMENT
}
