/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.processor.common.storefile;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.FileDisposition;
import dev.daymor.ultimanexus.jvm.annotation.ImageFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies the pairing of a record's picture with the attachment it is uploaded to, and what the
 * frontends read from it: the variants by name, their widths, and the declared shape.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ImageRenditionSetTest {

    /** The uploaded source attachment. */
    private static final String PHOTO_NAME = "photo";

    /** The derived rendition attachment. */
    private static final String THUMBNAIL_NAME = "photoThumbnail";

    /** The small size. */
    private static final int SMALL = 144;

    /** The large size. */
    private static final int LARGE = 512;

    /** The width of the large rendition in a nine-by-sixteen shape. */
    private static final int PORTRAIT_LARGE_WIDTH = 288;

    /** The default encoding quality. */
    private static final int QUALITY = 82;

    /** The width part of the portrait shape. */
    private static final int PORTRAIT_WIDTH = 9;

    /** The height part of the portrait shape. */
    private static final int PORTRAIT_HEIGHT = 16;

    /** The square shape. */
    private static final String SQUARE = "1:1";

    @Test
    void shouldPairTheRenditionsWithTheirSourceWhenAnImageSetIsDeclared() {

        final StoreFileConfigs attachments = new StoreFileConfigs(List.of(files(), photo(), thumbnail(SQUARE)));

        final ImageRenditionSet picture = attachments.firstImageRenditionSet().orElseThrow();

        assertThat(picture.source().name()).isEqualTo(PHOTO_NAME);
        assertThat(picture.renditions().name()).isEqualTo(THUMBNAIL_NAME);
    }

    @Test
    void shouldFindNoPictureWhenNoAttachmentDeclaresImageRenditions() {

        final StoreFileConfigs attachments = new StoreFileConfigs(List.of(files(), photo()));

        assertThat(attachments.firstImageRenditionSet()).isEmpty();
    }

    @Test
    void shouldNameEveryVariantFromItsSizeAndFormatWhenListed() {

        final ImageRenditionSet picture = new ImageRenditionSet(photo(), thumbnail(SQUARE));

        assertThat(picture.variants()).containsExactly(new ImageRenditionSet.Variant(SMALL, "144.webp", SMALL),
            new ImageRenditionSet.Variant(LARGE, "512.webp", LARGE));
    }

    @Test
    void shouldNarrowTheWidthWhenTheShapeIsPortrait() {

        final ImageRenditionSet picture
            = new ImageRenditionSet(photo(), thumbnail(PORTRAIT_WIDTH + ":" + PORTRAIT_HEIGHT));

        assertThat(picture.widthOf(LARGE)).isEqualTo(PORTRAIT_LARGE_WIDTH);
        assertThat(picture.aspectWidth()).isEqualTo(PORTRAIT_WIDTH);
        assertThat(picture.aspectHeight()).isEqualTo(PORTRAIT_HEIGHT);
    }

    @Test
    void shouldTakeTheSizeAsTheWidthWhenEveryImageKeepsItsOwnShape() {

        final ImageRenditionSet picture = new ImageRenditionSet(photo(), thumbnail(""));

        assertThat(picture.widthOf(LARGE)).isEqualTo(LARGE);
        assertThat(picture.aspectWidth()).isZero();
    }

    @Test
    void shouldRefuseRenditionsWhenTheyAreDerivedFromAnotherAttachment() {

        final StoreFileConfig other = new StoreFileConfig(true, "cover", "", "", List.of(), FileDisposition.AUTO);

        assertThatThrownBy(() -> new ImageRenditionSet(other, thumbnail(SQUARE)))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(THUMBNAIL_NAME);
    }

    @Test
    void shouldRefuseAnAttachmentWhenItDeclaresNoRenditions() {

        assertThatThrownBy(() -> new ImageRenditionSet(files(), photo())).isInstanceOf(IllegalArgumentException.class);
    }

    private static StoreFileConfig files() {

        return new StoreFileConfig(true, "", "", "", List.of(), FileDisposition.AUTO);
    }

    private static StoreFileConfig photo() {

        return new StoreFileConfig(true, PHOTO_NAME, "", "5MB", List.of("image/png", "image/jpeg"),
            FileDisposition.AUTO, new AttachmentRole(true, "", "", List.of()));
    }

    private static StoreFileConfig thumbnail(final String aspect) {

        return new StoreFileConfig(true, THUMBNAIL_NAME, "", "", List.of(), FileDisposition.AUTO,
            AttachmentRole.imageRenditions(PHOTO_NAME,
                ImageRenditionConfig.of(aspect, List.of(SMALL, LARGE), ImageFormat.WEBP, QUALITY)));
    }
}
