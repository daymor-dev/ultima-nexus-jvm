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

package dev.daymor.ultimanexus.jvm.processor.java.spring.file;

import java.util.List;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.annotation.FileDisposition;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape.DerivedAttachment;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape.Origin;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileControllerGeneratorConfig.AttachmentPath;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileControllerGeneratorConfig.FileTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileControllerGeneratorConfig.StoragePolicy;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.RowScope.ScopedRows;

/**
 * Builds the configurations and shapes the file generator tests generate from: a track's artwork,
 * held as one inspected file, and the renditions derived from it; and a track's cover, whose backdrop is
 * derived from it in the background.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FileGeneratorFixtures {

    /** The entity package. */
    static final String PACKAGE_NAME = "com.example.music";

    /** The artwork's current-upload table, which its renditions follow too. */
    static final String CURRENT_TABLE = "track_artwork_current";

    /** The renditions' variants, fixed by their declaration. */
    static final List<String> VARIANTS = List.of("144.webp", "512.webp");

    /** The cover's current-upload table, which its backdrop follows too. */
    static final String COVER_CURRENT_TABLE = "track_cover_current";

    /** The stem of the backdrop derived from the cover in the background. */
    static final String BACKDROP_STEM = "TrackCoverBackdrop";

    /** The name of the owner's service. */
    private static final String TRACK_SERVICE = "TrackService";

    /** The file entity type suffix. */
    private static final String ENTITY_SUFFIX = "FileEntity";

    /** The file repository type suffix. */
    private static final String REPOSITORY_SUFFIX = "FileRepository";

    /** The stem of the rendition attachment the fixtures derive. */
    private static final String RENDITION_STEM = "TrackArtworkRendition";

    /** The entity the attachments hang off. */
    private static final String OWNER = "Track";

    /** The processor name written to {@code @Generated}. */
    private static final String PROCESSOR = "test.Processor";

    /** The owning entity's REST path. */
    private static final String PATH = "/api/tracks";

    /** The suffix of a generated background derivation. */
    private static final String DERIVATION_SUFFIX = "Derivation";

    private FileGeneratorFixtures() {

        // Not instantiable
    }

    /**
     * The configuration of an attachment of the track.
     *
     * @param  qualified the attachment's type-name stem, for example {@code TrackArtwork}.
     * @param  segment   the attachment's path segment.
     * @param  bucket    the attachment's bucket.
     * @return           the configuration.
     */
    static FileControllerGeneratorConfig config(final String qualified, final String segment, final String bucket) {

        return configWith(qualified, segment, bucket, RowScope.open(TypeName.get(UUID.class)));
    }

    /**
     * The configuration of an attachment of a track owned by a subject, whose rows its generated
     * {@code TrackService} narrows to the caller.
     *
     * @param  qualified the attachment's type-name stem, for example {@code TrackArtwork}.
     * @param  segment   the attachment's path segment.
     * @param  bucket    the attachment's bucket.
     * @return           the configuration.
     */
    static
        FileControllerGeneratorConfig ownedConfig(final String qualified, final String segment, final String bucket) {

        return configWith(qualified, segment, bucket, scoped(true));
    }

    /**
     * The configuration of an attachment of a track scoped by a tenant and owned by nobody, whose rows its generated
     * {@code TrackService} confines to the caller's tenant.
     *
     * @param  qualified the attachment's type-name stem, for example {@code TrackArtwork}.
     * @param  segment   the attachment's path segment.
     * @param  bucket    the attachment's bucket.
     * @return           the configuration.
     */
    static
        FileControllerGeneratorConfig tenantConfig(final String qualified, final String segment, final String bucket) {

        return configWith(qualified, segment, bucket, scoped(false));
    }

    private static RowScope scoped(final boolean owned) {

        return new RowScope(TypeName.get(UUID.class), new ScopedRows(ClassName.get(PACKAGE_NAME, TRACK_SERVICE),
            ClassName.get(PACKAGE_NAME, OWNER), OWNER, owned), null);
    }

    private static RowScope probed() {

        return new RowScope(TypeName.get(UUID.class), null, new ScopedRows(ClassName.get(PACKAGE_NAME, TRACK_SERVICE),
            ClassName.get(PACKAGE_NAME, OWNER), OWNER, false));
    }

    /**
     * The configuration of an attachment of an open entity whose owner is read to tell a missing record from one
     * without a file.
     *
     * @param  qualified the attachment's type-name stem.
     * @param  segment   the attachment's path segment.
     * @param  bucket    the storage bucket.
     * @return           the configuration.
     */
    static
        FileControllerGeneratorConfig probedConfig(final String qualified, final String segment, final String bucket) {

        return configWith(qualified, segment, bucket, probed());
    }

    private static FileControllerGeneratorConfig configWith(
        final String qualified, final String segment, final String bucket, final RowScope rows) {

        final FileTypes types = new FileTypes(ClassName.get(PACKAGE_NAME, qualified + ENTITY_SUFFIX),
            ClassName.get(PACKAGE_NAME, qualified + REPOSITORY_SUFFIX));
        final StoragePolicy storage = new StoragePolicy(bucket, FileDisposition.AUTO, List.of("image/png"), 1024L);

        return new FileControllerGeneratorConfig(PACKAGE_NAME, qualified, new AttachmentPath(OWNER, PATH, segment),
            rows, storage, types, PROCESSOR);
    }

    /**
     * The track's artwork: one file, checked by an inspector, with renditions derived from it.
     *
     * @return the shape.
     */
    static AttachmentShape artwork() {

        return new AttachmentShape(true, Origin.UPLOADED, List.of(ClassName.get(PACKAGE_NAME, "PngSignature")),
            List.of(new DerivedAttachment("artworkRendition", "track_artwork_rendition",
                ClassName.get(PACKAGE_NAME, "TrackArtworkRenditionFileEntity"),
                ClassName.get(PACKAGE_NAME, "TrackArtworkRenditionFileRepository"),
                ClassName.get(PACKAGE_NAME, "ArtworkRenditions"),
                ClassName.get(PACKAGE_NAME, RENDITION_STEM + DERIVATION_SUFFIX), false)),
            attachments("TrackArtwork"), CURRENT_TABLE, List.of());
    }

    /**
     * The track's audio: any number of files, stored once however many carry the same bytes.
     *
     * @return the shape.
     */
    static AttachmentShape audio() {

        return new AttachmentShape(false, Origin.UPLOADED, List.of(), List.of(), attachments("TrackAudio"),
            new AttachmentShape.Tables("", "track_audio_file_blob"), List.of());
    }

    /**
     * The track's cover: one file, stored as sent, with a backdrop derived from it in the background.
     *
     * @return the shape.
     */
    static AttachmentShape cover() {

        return new AttachmentShape(true, Origin.UPLOADED, List.of(), List.of(backdropDerivation()),
            attachments("TrackCover"), COVER_CURRENT_TABLE, List.of());
    }

    /**
     * The backdrop derived from the track's cover in the background, as the cover's pipeline sees it.
     *
     * @return the derived attachment.
     */
    static DerivedAttachment backdropDerivation() {

        final ClassName handler = ClassName.get(PACKAGE_NAME, BACKDROP_STEM + DERIVATION_SUFFIX);

        return new DerivedAttachment("coverBackdrop", "track_cover_backdrop",
            ClassName.get(PACKAGE_NAME, BACKDROP_STEM + ENTITY_SUFFIX),
            ClassName.get(PACKAGE_NAME, BACKDROP_STEM + REPOSITORY_SUFFIX),
            ClassName.get(PACKAGE_NAME, "CoverBackdrops"), handler, true);
    }

    /**
     * The backdrop derived from the track's cover in the background.
     *
     * @return the shape.
     */
    static AttachmentShape backdrop() {

        return new AttachmentShape(false, Origin.DERIVED_IN_BACKGROUND, List.of(), List.of(),
            attachments(BACKDROP_STEM), COVER_CURRENT_TABLE, List.of());
    }

    /**
     * The renditions derived from the track's artwork.
     *
     * @return the shape.
     */
    static AttachmentShape rendition() {

        return new AttachmentShape(false, Origin.DERIVED_ON_UPLOAD, List.of(), List.of(), attachments(RENDITION_STEM),
            CURRENT_TABLE, VARIANTS);
    }

    /**
     * The attachment service type of an attachment.
     *
     * @param  qualified the attachment's type-name stem.
     * @return           the service type.
     */
    static ClassName attachments(final String qualified) {

        return ClassName.get(PACKAGE_NAME, qualified + "FileAttachments");
    }
}
