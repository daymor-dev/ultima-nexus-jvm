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

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares the streamable renditions an audio {@code FileDerivation} bean produces from an uploaded audio
 * file.
 *
 * <p>
 * Written on a subclass of the framework's {@code AudioRenditionDerivation}, which the derived
 * {@link StoreFile} names as its {@link StoreFile#derivation() derivation}. Whenever an audio file is stored
 * in the source attachment, the deployment's audio renderer (ffmpeg, in a fenced child process) checks that
 * the bytes are audio, then encodes one file per declared {@link AudioRendition}. Used with
 * {@link Derive#IN_BACKGROUND} — the normal choice, an encode takes seconds to minutes — the upload is
 * answered at once and the renditions follow from a durable job whose state, attempts and last error are
 * read at {@code GET …/{id}/<attachment>/derivation}.
 * </p>
 *
 * <p>
 * The retention is {@code RUNTIME} and the annotation is {@link Inherited}: the derivation reads it when the
 * bean is created, so the declaration sits next to the class that uses it and needs no code generation.
 * The limits that protect the host (longest input, largest output, timeout) are deployment settings, not
 * part of the declaration.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @StoreFile(name = "audio", contentTypes = "audio/*", maxSize = "200MB", single = true)
 * @StoreFile(name = "stream", derivedFrom = "audio", derive = Derive.IN_BACKGROUND, derivation = TrackStreams.class)
 * public record Track(@Nullable UUID id, String title) {}
 *
 * @Component
 * @AudioRenditions({
 *     @AudioRendition(name = "stream", bitrateKbps = 128),
 *     @AudioRendition(name = "preview", bitrateKbps = 48, channels = 1)
 * })
 * class TrackStreams extends AudioRenditionDerivation {
 *
 *     TrackStreams(AudioRenditionPort renderer) {
 *
 *         super(renderer);
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    AudioRendition
 * @see    StoreFile#derivation()
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Inherited
public @interface AudioRenditions {

    /**
     * The renditions to produce, in the order they are listed.
     *
     * @return at least one rendition, with distinct names.
     */
    AudioRendition[] value();
}
