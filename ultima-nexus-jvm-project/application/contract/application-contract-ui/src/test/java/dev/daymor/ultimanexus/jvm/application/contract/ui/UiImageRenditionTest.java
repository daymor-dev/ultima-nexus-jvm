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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies the addresses and hints a list thumbnail is drawn with: one address per rendition, a
 * {@code srcset} naming each width, a fallback that is never the largest rendition, and a box keeping
 * the declared shape.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class UiImageRenditionTest {

    /** The entity's REST base, API prefix included. */
    private static final String BASE = "/api/manifests";

    /** The derived attachment holding the renditions. */
    private static final String ATTACHMENT = "photoThumbnail";

    /** The record the thumbnail belongs to. */
    private static final String ID = "7";

    /** The small rendition. */
    private static final UiImageRendition.Variant SMALL = new UiImageRendition.Variant("144.webp", 144);

    /** The large rendition. */
    private static final UiImageRendition.Variant LARGE = new UiImageRendition.Variant("512.webp", 512);

    /** A rendition narrower than any thumbnail box. */
    private static final UiImageRendition.Variant TINY = new UiImageRendition.Variant("32.webp", 32);

    /** The longer part of a sixteen-by-nine shape. */
    private static final int SIXTEEN = 16;

    /** The shorter part of a sixteen-by-nine shape. */
    private static final int NINE = 9;

    /** The shorter side of a sixteen-by-nine thumbnail box. */
    private static final int SHORT_SIDE = 27;

    /** The address prefix every rendition of the record shares. */
    private static final String RECORD_VARIANTS = BASE + "/" + ID + "/" + ATTACHMENT + "/variants/";

    @Test
    void shouldAddressEachRenditionByItsVariantWhenBuildingTheSrcset() {

        final UiImageRendition thumbnail = UiImageRendition.thumbnail(ATTACHMENT, List.of(SMALL, LARGE), 1, 1);

        assertThat(thumbnail.srcset(BASE, ID))
            .isEqualTo(RECORD_VARIANTS + "144.webp 144w, " + RECORD_VARIANTS + "512.webp 512w");
    }

    @Test
    void shouldFallBackToTheSmallestSharpRenditionWhenSrcsetIsIgnored() {

        final UiImageRendition thumbnail = UiImageRendition.thumbnail(ATTACHMENT, List.of(LARGE, SMALL), 1, 1);

        assertThat(thumbnail.src(BASE, ID)).isEqualTo(RECORD_VARIANTS + SMALL.name());
    }

    @Test
    void shouldFallBackToTheWidestRenditionWhenNoneFillsTheBox() {

        final UiImageRendition thumbnail = UiImageRendition.thumbnail(ATTACHMENT, List.of(TINY), 1, 1);

        assertThat(thumbnail.src(BASE, ID)).endsWith(TINY.name());
    }

    @Test
    void shouldKeepTheDeclaredShapeWhenSizingTheBox() {

        final UiImageRendition wide = UiImageRendition.thumbnail(ATTACHMENT, List.of(LARGE), SIXTEEN, NINE);
        final UiImageRendition tall = UiImageRendition.thumbnail(ATTACHMENT, List.of(LARGE), NINE, SIXTEEN);

        assertThat(wide.boxWidth()).isEqualTo(UiImageRendition.THUMBNAIL_SIDE);
        assertThat(wide.boxHeight()).isEqualTo(SHORT_SIDE);
        assertThat(tall.boxWidth()).isEqualTo(SHORT_SIDE);
        assertThat(tall.boxHeight()).isEqualTo(UiImageRendition.THUMBNAIL_SIDE);
    }

    @Test
    void shouldLeaveTheHeightOpenWhenEveryImageKeepsItsOwnShape() {

        final UiImageRendition thumbnail = UiImageRendition.thumbnail(ATTACHMENT, List.of(LARGE), 0, 0);

        assertThat(thumbnail.boxHeight()).isZero();
        assertThat(thumbnail.sizes()).isEqualTo(UiImageRendition.THUMBNAIL_SIDE + "px");
    }

    @Test
    void shouldEncodeTheIdentifierWhenItHoldsPathBreakingCharacters() {

        final UiImageRendition thumbnail = UiImageRendition.thumbnail(ATTACHMENT, List.of(SMALL), 1, 1);

        assertThat(thumbnail.url(BASE, "a b/c", SMALL.name())).startsWith(BASE + "/a%20b%2Fc/");
    }

    @Test
    void shouldRefuseRenditionSetWhenItRendersNothing() {

        assertThatThrownBy(() -> new UiImageRendition(ATTACHMENT, List.of(), 1, 1))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
