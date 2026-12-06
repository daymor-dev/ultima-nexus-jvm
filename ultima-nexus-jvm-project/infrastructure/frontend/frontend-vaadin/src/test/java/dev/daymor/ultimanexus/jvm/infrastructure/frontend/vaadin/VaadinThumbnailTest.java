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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.vaadin;

import java.util.List;

import com.vaadin.flow.component.html.Image;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiImageRendition;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link VaadinThumbnail}, verifying that a list thumbnail offers every rendition with its
 * width, tells the browser how wide it is drawn, loads lazily, and keeps the declared shape.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class VaadinThumbnailTest {

    /** The entity's REST base, API prefix included. */
    private static final String BASE = "/api/manifests";

    /** The record the thumbnail belongs to. */
    private static final String ID = "42";

    /** What the picture shows. */
    private static final String ALT = "Harbour crossing";

    /** The square rendition set of two sizes. */
    private static final UiImageRendition SQUARE = UiImageRendition.thumbnail("photoThumbnail",
        List.of(new UiImageRendition.Variant("144.webp", 144), new UiImageRendition.Variant("512.webp", 512)), 1, 1);

    /** A rendition set keeping each image's own shape. */
    private static final UiImageRendition OWN_SHAPE
        = UiImageRendition.thumbnail("scanRendition", List.of(new UiImageRendition.Variant("640.webp", 640)), 0, 0);

    /** The side of a square thumbnail box, as CSS. */
    private static final String SIDE = UiImageRendition.THUMBNAIL_SIDE + "px";

    @Test
    void shouldOfferEveryRenditionWithItsWidthWhenDrawn() {

        final Image image = VaadinThumbnail.of(SQUARE, BASE, ID, ALT);

        assertThat(image.getElement().getAttribute("srcset")).isEqualTo(SQUARE.srcset(BASE, ID));
        assertThat(image.getElement().getAttribute("sizes")).isEqualTo(SIDE);
        assertThat(image.getSrc()).isEqualTo(SQUARE.src(BASE, ID));
    }

    @Test
    void shouldLoadLazilyAndDecodeOffTheMainThreadWhenDrawn() {

        final Image image = VaadinThumbnail.of(SQUARE, BASE, ID, ALT);

        assertThat(image.getElement().getAttribute("loading")).isEqualTo("lazy");
        assertThat(image.getElement().getAttribute("decoding")).isEqualTo("async");
    }

    @Test
    void shouldDescribeThePictureAndKeepItsBoxWhenDrawn() {

        final Image image = VaadinThumbnail.of(SQUARE, BASE, ID, ALT);

        assertThat(image.getAlt()).contains(ALT);
        assertThat(image.getWidth()).isEqualTo(SIDE);
        assertThat(image.getHeight()).isEqualTo(SIDE);
        assertThat(image.getClassNames()).contains(VaadinThumbnail.CLASS_NAME);
    }

    @Test
    void shouldLeaveTheHeightToThePictureWhenEveryImageKeepsItsOwnShape() {

        final Image image = VaadinThumbnail.of(OWN_SHAPE, BASE, ID, ALT);

        assertThat(image.getHeight()).isNull();
    }
}
