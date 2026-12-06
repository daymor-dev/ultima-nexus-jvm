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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.annotation.FileDisposition;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape.DerivedAttachment;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape.Origin;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileControllerGeneratorConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileControllerGeneratorConfig.AttachmentPath;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileControllerGeneratorConfig.FileTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileControllerGeneratorConfig.StoragePolicy;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.RowScope;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.RowScope.ScopedRows;

/**
 * Builds the configurations and shapes the reactive file generator tests generate from: a track's
 * audio (plain, streamed), its artwork (one inspected file with renditions derived from it) and the
 * renditions themselves, and a cover whose backdrop is derived from it in the background.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ReactiveFileFixtures {

    /** The artwork's current-upload table, which its renditions follow too. */
    static final String CURRENT_TABLE = "track_artwork_current";

    /** The renditions' variants, fixed by their declaration. */
    static final List<String> VARIANTS = List.of("144.webp", "512.webp");

    /** The stem of the attachment derived in the background. */
    static final String BACKDROP_STEM = "TrackCoverBackdrop";

    /** The cover's current-upload table, which its backdrop follows too. */
    static final String COVER_CURRENT_TABLE = "track_cover_current";

    /** The name of the owner's service. */
    private static final String TRACK_SERVICE = "TrackService";

    /** The name of the owner's entity. */
    private static final String TRACK_ENTITY = "TrackEntity";

    /** The entity package. */
    private static final String PACKAGE_NAME = "com.example.music";

    /** The entity the attachments hang off. */
    private static final String OWNER = "Track";

    /** The processor name written to {@code @Generated}. */
    private static final String PROCESSOR = "test.Processor";

    /** The suffix of a generated metadata entity. */
    private static final String ENTITY_SUFFIX = "FileEntity";

    /** The suffix of a generated background derivation. */
    private static final String DERIVATION_SUFFIX = "Derivation";

    /** The suffix of a generated attachment service. */
    private static final String ATTACHMENTS_SUFFIX = "FileAttachments";

    /** The stem of the rendition attachment. */
    private static final String RENDITION_STEM = "TrackArtworkRendition";

    private ReactiveFileFixtures() {

        // Not instantiable
    }

    /**
     * The configuration of an attachment of the track; the reactive stack writes through the entity
     * template, so the entity doubles as the repository type.
     *
     * @param  stem    the attachment's type-name stem, for example {@code TrackArtwork}.
     * @param  segment the attachment's path segment.
     * @return         the configuration.
     */
    static FileControllerGeneratorConfig config(final String stem, final String segment) {

        return configWith(stem, segment, RowScope.open(TypeName.get(UUID.class)));
    }

    /**
     * The configuration of an attachment of a track owned by a subject, whose rows its generated
     * {@code TrackService} reads narrowed to the caller's scope.
     *
     * @param  stem    the attachment's type-name stem, for example {@code TrackArtwork}.
     * @param  segment the attachment's path segment.
     * @return         the configuration.
     */
    static FileControllerGeneratorConfig ownedConfig(final String stem, final String segment) {

        return configWith(stem, segment, scoped(true));
    }

    /**
     * The configuration of an attachment of a track scoped by a tenant alone, which no reactive store confines.
     *
     * @param  stem    the attachment's type-name stem, for example {@code TrackArtwork}.
     * @param  segment the attachment's path segment.
     * @return         the configuration.
     */
    static FileControllerGeneratorConfig tenantConfig(final String stem, final String segment) {

        return configWith(stem, segment, scoped(false));
    }

    private static RowScope scoped(final boolean owned) {

        return new RowScope(TypeName.get(UUID.class), new ScopedRows(ClassName.get(PACKAGE_NAME, TRACK_SERVICE),
            ClassName.get(PACKAGE_NAME, TRACK_ENTITY), OWNER, owned), null);
    }

    /**
     * The configuration of an attachment of an open entity whose owner is read to tell a missing record from one
     * without a file.
     *
     * @param  stem    the attachment's type-name stem.
     * @param  segment the attachment's path segment.
     * @return         the configuration.
     */
    static FileControllerGeneratorConfig probedConfig(final String stem, final String segment) {

        return configWith(stem, segment,
            new RowScope(TypeName.get(UUID.class), null, new ScopedRows(ClassName.get(PACKAGE_NAME, TRACK_SERVICE),
                ClassName.get(PACKAGE_NAME, TRACK_ENTITY), OWNER, false)));
    }

    private static
        FileControllerGeneratorConfig configWith(final String stem, final String segment, final RowScope rows) {

        final ClassName entity = ClassName.get(PACKAGE_NAME, stem + ENTITY_SUFFIX);
        final StoragePolicy storage
            = new StoragePolicy(stem.toLowerCase(Locale.ROOT), FileDisposition.AUTO, List.of("image/png"), 1024L);

        return new FileControllerGeneratorConfig(PACKAGE_NAME, stem, new AttachmentPath(OWNER, "/api/tracks", segment),
            rows, storage, new FileTypes(entity, entity), PROCESSOR);
    }

    /**
     * A plain attachment: many files, streamed, nothing read before storing.
     *
     * @return the shape.
     */
    static AttachmentShape audio() {

        return AttachmentShape.plain(ClassName.get(PACKAGE_NAME, "TrackAudio" + ATTACHMENTS_SUFFIX));
    }

    /**
     * The track's artwork: one file, checked by an inspector, with renditions derived from it.
     *
     * @return the shape.
     */
    static AttachmentShape artwork() {

        final ClassName rendition = ClassName.get(PACKAGE_NAME, RENDITION_STEM + ENTITY_SUFFIX);

        return new AttachmentShape(true, Origin.UPLOADED, List.of(ClassName.get(PACKAGE_NAME, "PngSignature")),
            List.of(new DerivedAttachment("artworkRendition", "track_artwork_rendition", rendition, rendition,
                ClassName.get(PACKAGE_NAME, "ArtworkRenditions"),
                ClassName.get(PACKAGE_NAME, RENDITION_STEM + DERIVATION_SUFFIX), false)),
            ClassName.get(PACKAGE_NAME, "TrackArtwork" + ATTACHMENTS_SUFFIX), CURRENT_TABLE, List.of());
    }

    /**
     * The track's cover: one file, nothing read before storing, with a backdrop derived from it in the background.
     *
     * @return the shape.
     */
    static AttachmentShape cover() {

        return new AttachmentShape(true, Origin.UPLOADED, List.of(), List.of(backdropDerivation()),
            ClassName.get(PACKAGE_NAME, "TrackCover" + ATTACHMENTS_SUFFIX), COVER_CURRENT_TABLE, List.of());
    }

    /**
     * The backdrop derived from the track's cover in the background, as the cover's pipeline sees it.
     *
     * @return the derived attachment.
     */
    static DerivedAttachment backdropDerivation() {

        final ClassName backdrop = ClassName.get(PACKAGE_NAME, BACKDROP_STEM + ENTITY_SUFFIX);

        return new DerivedAttachment("coverBackdrop", "track_cover_backdrop", backdrop, backdrop,
            ClassName.get(PACKAGE_NAME, "CoverBackdrops"),
            ClassName.get(PACKAGE_NAME, BACKDROP_STEM + DERIVATION_SUFFIX), true);
    }

    /**
     * The backdrop derived from the track's cover in the background.
     *
     * @return the shape.
     */
    static AttachmentShape backdrop() {

        return new AttachmentShape(false, Origin.DERIVED_IN_BACKGROUND, List.of(), List.of(),
            ClassName.get(PACKAGE_NAME, BACKDROP_STEM + ATTACHMENTS_SUFFIX), COVER_CURRENT_TABLE, List.of());
    }

    /**
     * The renditions derived from the track's artwork.
     *
     * @return the shape.
     */
    static AttachmentShape rendition() {

        return new AttachmentShape(false, Origin.DERIVED_ON_UPLOAD, List.of(), List.of(),
            ClassName.get(PACKAGE_NAME, RENDITION_STEM + ATTACHMENTS_SUFFIX), CURRENT_TABLE, VARIANTS);
    }
}
