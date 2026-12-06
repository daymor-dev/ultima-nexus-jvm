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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.storefile.ImageRenditionSet;

/**
 * Emits what an entity's image renditions add to its generated Vaadin list view and htmx controller: the
 * rendition set as a constant, from which each row's thumbnail is drawn.
 *
 * <p>
 * Both renderers read the same neutral {@code UiImageRendition}, so a list shows the same picture at the
 * same size whichever renders it. The variant names and widths come from the declaration, never typed
 * by hand, so a thumbnail always asks for a rendition the server stores.
 * </p>
 *
 * {@snippet :
 *
 * FrontendThumbnails thumbnails = new FrontendThumbnails(storeFiles.firstImageRenditionSet().orElse(null));
 *
 * if (thumbnails.applies()) {
 *
 *     type.addField(thumbnails.field());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ImageRenditionSet
 * @since  0.9.0
 */
final class FrontendThumbnails {

    /** The constant holding the rendition set. */
    static final String CONSTANT = "THUMBNAIL";

    /** The entity's picture, or {@code null} when it declares none. */
    private final @Nullable ImageRenditionSet images;

    /**
     * Creates the emission for one entity.
     *
     * @param images the entity's picture, or {@code null} when it declares none.
     */
    FrontendThumbnails(final @Nullable ImageRenditionSet images) {

        this.images = images;
    }

    /**
     * Whether the entity's list rows lead with a picture.
     *
     * @return {@code true} when the entity declares image renditions.
     */
    boolean applies() {

        return images != null;
    }

    /**
     * The rendition-set constant.
     *
     * @return                       the {@code private static final UiImageRendition THUMBNAIL} field.
     * @throws IllegalStateException when the entity declares no image renditions.
     */
    FieldSpec field() {

        if (images == null) {

            throw new IllegalStateException("The entity declares no image renditions");
        }
        final CodeBlock.Builder variants = CodeBlock.builder().add("$T.of(", FrontendClassNames.LIST);
        boolean first = true;

        for (final ImageRenditionSet.Variant variant: images.variants()) {

            if (!first) {

                variants.add(", ");
            }
            variants.add("new $T($S, $L)", FrontendClassNames.UI_IMAGE_RENDITION_VARIANT, variant.name(),
                variant.width());
            first = false;
        }
        variants.add(")");

        return FieldSpec
            .builder(FrontendClassNames.UI_IMAGE_RENDITION, CONSTANT, Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
            .initializer("$T.thumbnail($S, $L, $L, $L)", FrontendClassNames.UI_IMAGE_RENDITION,
                images.renditions().name(), variants.build(), images.aspectWidth(), images.aspectHeight())
            .build();
    }
}
