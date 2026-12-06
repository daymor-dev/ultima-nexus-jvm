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
 * When the files of a derived {@link StoreFile} attachment are computed from its source.
 *
 * <p>
 * {@link #ON_UPLOAD} computes them inside the upload of the source: the upload is answered only once every
 * derived file is stored, and a source the derivation cannot read is refused with
 * {@code 415 Unsupported Media Type}. {@link #IN_BACKGROUND} answers the upload as soon as the source is
 * stored and computes the derived files afterwards, as a durable background job — the choice for a
 * derivation slow enough that a client should not wait for it, such as a large rendition or a video
 * poster. The derivation's progress is then readable at
 * {@code GET …/{id}/<name>/derivation}.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @StoreFile(name = "artwork", contentTypes = "image/png", maxSize = "5MB", single = true)
 * @StoreFile(
 *     name = "artworkBackdrop",
 *     derivedFrom = "artwork",
 *     derive = Derive.IN_BACKGROUND,
 *     image = @ImageRenditions(aspect = "16:9", sizes = 640))
 * public record Recording(@Nullable UUID id, String title) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    StoreFile#derive()
 * @since  0.9.0
 */
public enum Derive {

    /**
     * Computes the derived files before the upload of the source is answered.
     *
     * <p>
     * The default: an upload answered {@code 201} is one whose derived files exist, and a source the
     * derivation refuses stores nothing.
     * </p>
     */
    ON_UPLOAD,

    /**
     * Computes the derived files after the upload of the source is answered, as a durable background job.
     *
     * <p>
     * The upload stores and records the source, makes it current and schedules the derivation; the job
     * derives the files of the upload that is still current when it runs, so a newer upload supersedes a
     * derivation not yet started. It needs the framework's job queue in the application.
     * </p>
     */
    IN_BACKGROUND
}
