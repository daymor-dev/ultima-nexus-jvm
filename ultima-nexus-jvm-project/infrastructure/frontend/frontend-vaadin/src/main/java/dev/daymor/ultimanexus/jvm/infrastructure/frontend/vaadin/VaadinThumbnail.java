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

import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.dom.Element;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiImageRendition;

/**
 * Draws a record's picture as a list thumbnail read from the entity's image renditions.
 *
 * <p>
 * The image carries every rendition as a {@code srcset} with a width descriptor and a {@code sizes} hint
 * naming the width it is drawn at, so the browser fetches the smallest rendition that stays sharp on the
 * screen's pixel density. It loads lazily — a long list fetches only the rows scrolled into view — and
 * decodes off the main thread. Its box keeps the rendition set's shape whether or not the picture
 * arrives, so a row does not jump as it loads; a record without a picture leaves the box to its alt
 * text.
 * </p>
 *
 * {@snippet :
 *
 * Image image = VaadinThumbnail.of(rendition, "/api/manifests", id, "Harbour crossing");
 * }
 *
 * @author Malcolm Rozé
 * @see    UiImageRendition
 * @since  0.9.0
 */
public final class VaadinThumbnail {

    /** The class every list thumbnail carries, so a theme can restyle them all at once. */
    public static final String CLASS_NAME = "un-thumbnail";

    /** The CSS unit the box is sized in. */
    private static final String PIXELS = "px";

    private VaadinThumbnail() {

        // Not instantiable
    }

    /**
     * The thumbnail of one record.
     *
     * {@snippet :
     * grid.addComponentColumn(row -> VaadinThumbnail.of(rendition, base, accessor.idOf(row), labelOf(row)));
     * }
     *
     * @param  rendition    the rendition set and the thumbnail's box.
     * @param  resourceBase the entity's REST base, API prefix included, such as {@code /api/manifests}.
     * @param  id           the record's identifier.
     * @param  alt          what the picture shows, for a screen reader and for a record without one.
     * @return              the image.
     */
    public static
        Image of(final UiImageRendition rendition, final String resourceBase, final Object id, final String alt) {

        final Image image = new Image(rendition.src(resourceBase, id), alt);
        image.addClassName(CLASS_NAME);
        image.setWidth(rendition.boxWidth() + PIXELS);

        if (rendition.boxHeight() > 0) {

            image.setHeight(rendition.boxHeight() + PIXELS);
        }
        image.getStyle().set("object-fit", "cover");
        final Element element = image.getElement();
        element.setAttribute("srcset", rendition.srcset(resourceBase, id));
        element.setAttribute("sizes", rendition.sizes());
        element.setAttribute("loading", "lazy");
        element.setAttribute("decoding", "async");

        return image;
    }
}
