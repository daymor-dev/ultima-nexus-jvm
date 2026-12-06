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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Derive;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.ImageRenditions;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.PersonalData;
import dev.daymor.ultimanexus.jvm.annotation.StoreFile;

/**
 * Reactive domain record that owns binary attachments through
 * {@link StoreFile} on the non-blocking WebFlux + R2DBC stack.
 *
 * <p>
 * {@link PersistR2dbc} and {@link ExposeReactiveRest} give the record the
 * reactive persistence and REST surface, and {@link StoreFile} adds the file
 * sub-resource: a WebFlux {@code {Entity}FileSubResourceController} that
 * streams a {@code multipart/form-data} upload to the reactive
 * {@code ReactiveFileStoragePort} chunk by chunk and streams a download back as
 * a {@code Flux<DataBuffer>}, never blocking the event loop. Only the metadata
 * row crosses the R2DBC persistence adapter; the bytes cross the neutral
 * storage seam. This proves {@code @StoreFile} is as reactive-shaped as it is
 * servlet-shaped.
 * </p>
 *
 * <p>
 * The seal shows the server-computed attachments on the reactive stack: the
 * {@code seal} upload is held (within its 64KB ceiling) so {@link PngSignature}
 * can read it and {@link SealPreviews} can render its thumbnails, both on a
 * bounded worker pool rather than the event loop, before anything is stored.
 * The derived {@code sealPreview} files are then stored and recorded against
 * the same manifest, and read by name at
 * {@code GET /manifests/{id}/sealPreview/variants/{variant}}.
 * </p>
 *
 * <p>
 * The photo shows the same pipeline with no hand-written derivation at all:
 * {@link ImageRenditions} on the derived {@code photoThumbnail} declares a
 * square rendition at 144 and 512 pixels, the processor generates the
 * derivation, {@code ManifestPhotoThumbnailImageRenditions}, and the ffmpeg
 * renderer crops, scales and encodes each size as WebP — read at
 * {@code GET /manifests/{id}/photoThumbnail/variants/144.webp}. A photo whose
 * bytes are not a decodable image is refused with {@code 415}, keeping
 * nothing.
 * </p>
 *
 * <p>
 * The photo's {@code photoBackdrop} is the same rendition declared with
 * {@code derive = Derive.IN_BACKGROUND}: the upload is answered as soon as the
 * photo is stored, and a reactive job on the framework's R2DBC job queue
 * renders the 16:9 backdrop afterwards. Its state is read at
 * {@code GET /manifests/{id}/photoBackdrop/derivation}, and the backdrop
 * itself at {@code …/photoBackdrop/variants/640.webp} once that state reads
 * {@code SUCCEEDED}.
 * </p>
 *
 * {@snippet :
 *
 * Manifest manifest = Manifest.builder().reference("MANIFEST-1").build();
 * }
 *
 * <p>
 * {@link PersonalData} additionally makes the manifest a data subject, so the
 * same access and erasure endpoints the blocking stack generates are generated
 * here over reactive operators — proving the privacy pack is as
 * reactive-shaped as it is servlet-shaped.
 * </p>
 *
 * @param  id        The unique identifier.
 * @param  reference The manifest reference (non-nullable).
 * @param  recipient The recipient's name — personal data, anonymized on
 *                   erasure.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeReactiveRest
@PersistR2dbc
@StoreFile(contentTypes = {
    "text/plain", "application/pdf"
}, maxSize = "1KB")
@StoreFile(name = "seal", contentTypes = "image/png", maxSize = "64KB", single = true, inspectors = PngSignature.class)
@StoreFile(name = "sealPreview", derivedFrom = "seal", derivation = SealPreviews.class)
@StoreFile(name = "photo", contentTypes = {
    "image/png", "image/jpeg", "image/webp"
}, maxSize = "2MB", single = true)
@StoreFile(name = "photoThumbnail", derivedFrom = "photo", image = @ImageRenditions(aspect = "1:1", sizes = {
    Manifest.THUMBNAIL_SIDE, Manifest.DETAIL_SIDE
}))
@StoreFile(
    name = "photoBackdrop",
    derivedFrom = "photo",
    derive = Derive.IN_BACKGROUND,
    image = @ImageRenditions(aspect = "16:9", sizes = Manifest.BACKDROP_WIDTH))
@PersonalData(subject = true)
@GenerateTests(performance = true)
public record Manifest(
    @Nullable UUID id, String reference, @PersonalData(anonymizedAs = "REDACTED") @Nullable String recipient) {

    /** The side of the square photo thumbnail a list row shows. */
    static final int THUMBNAIL_SIDE = 144;

    /** The side of the square photo on the detail screen. */
    static final int DETAIL_SIDE = 512;

    /** The width of the 16:9 photo backdrop, derived in the background. */
    static final int BACKDROP_WIDTH = 640;
}
