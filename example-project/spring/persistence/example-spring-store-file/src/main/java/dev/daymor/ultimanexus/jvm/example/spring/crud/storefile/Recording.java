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

package dev.daymor.ultimanexus.jvm.example.spring.crud.storefile;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Dedupe;
import dev.daymor.ultimanexus.jvm.annotation.Derive;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.ImageRenditions;
import dev.daymor.ultimanexus.jvm.annotation.StoreFile;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Recording entity showcasing two attachments of different kinds on one entity.
 *
 * <p>
 * Repeating {@link StoreFile} with a {@code name} generates a complete attachment stack per
 * declaration — its own metadata table, repository and endpoints — so each carries its own content
 * types and size limit. A recording's audio and its cover art are exactly that case: sharing one
 * bucket would force the looser of the two rules on both, so the artwork endpoint would accept a
 * 200 MB upload and the audio endpoint would accept a PNG.
 * </p>
 *
 * <p>
 * The name is also the path segment, so this entity serves
 * {@code POST /recordings/{id}/audio} and {@code POST /recordings/{id}/artwork}, each with the
 * matching list, download and delete endpoints beneath it.
 * </p>
 *
 * <p>
 * The audio declares {@link Dedupe#CHECKSUM}: its SHA-256 is computed while the upload streams to the store, so the
 * same track imported twice — by one recording or by two — is stored once. Each file keeps its own row and the
 * listing carries the checksum; the shared object goes only with the last file referencing it.
 * </p>
 *
 * <p>
 * The artwork holds one raster image, and the derived {@code artworkRendition} declares
 * {@link ImageRenditions}: every uploaded cover is decoded, cut to its centred square and stored as WebP
 * at 144, 512 and 840 pixels before the upload is answered — by a derivation the processor generates,
 * {@code RecordingArtworkRenditionImageRenditions}, over the ffmpeg renderer. A screen reads a size at
 * {@code GET /recordings/{id}/artworkRendition/variants/144.webp}, and a cover whose bytes are not a
 * decodable image is refused with {@code 415}. The raster types are listed one by one rather than as
 * {@code image/*}, which would admit a drawing no renderer can scale.
 * </p>
 *
 * <p>
 * The wide {@code artworkBackdrop} a player draws behind the track is derived from the same artwork, but
 * {@code derive = Derive.IN_BACKGROUND}: the upload is answered as soon as the artwork is stored, and a job on
 * the framework's queue renders the 16:9 backdrop afterwards. A client polls
 * {@code GET /recordings/{id}/artworkBackdrop/derivation} until it answers {@code SUCCEEDED}, then reads
 * {@code …/artworkBackdrop/variants/640.webp}; a newer artwork uploaded before the job ran replaces it, so only
 * the newest artwork's backdrop is ever rendered.
 * </p>
 *
 * {@snippet :
 *
 * Recording recording = new Recording(null, "REC-1");
 * }
 *
 * @param  id    The unique identifier.
 * @param  title The recording's title (non-nullable).
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateStack
@GenerateDto(mode = GenerateDtoMode.NONE)
@StoreFile(name = "audio", contentTypes = "audio/*", maxSize = "200MB", dedupe = Dedupe.CHECKSUM)
@StoreFile(name = "artwork", contentTypes = {
    "image/png", "image/jpeg", "image/webp", "image/heic", "image/avif"
}, maxSize = "5MB", single = true)
@StoreFile(name = "artworkRendition", derivedFrom = "artwork", image = @ImageRenditions(aspect = "1:1", sizes = {
    Recording.ARTWORK_SMALL_SIDE, Recording.ARTWORK_MEDIUM_SIDE, Recording.ARTWORK_LARGE_SIDE
}))
@StoreFile(
    name = "artworkBackdrop",
    derivedFrom = "artwork",
    derive = Derive.IN_BACKGROUND,
    image = @ImageRenditions(aspect = "16:9", sizes = Recording.BACKDROP_WIDTH))
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Recording(@Nullable UUID id, @NotBlank String title) {

    /** The side of the artwork a track list shows. */
    static final int ARTWORK_SMALL_SIDE = 144;

    /** The side of the artwork a player shows. */
    static final int ARTWORK_MEDIUM_SIDE = 512;

    /** The side of the artwork on a full-screen player. */
    static final int ARTWORK_LARGE_SIDE = 840;

    /** The width of the backdrop a player draws behind the track. */
    static final int BACKDROP_WIDTH = 640;
}
