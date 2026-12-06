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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.vaadin;

import java.util.Objects;

/**
 * A block of static content an {@link AbstractContentView} renders — a heading, a
 * paragraph, or a raw HTML fragment.
 *
 * <p>
 * The generated glue for a {@code @GeneratePage} content page instantiates these
 * and hands them to the base view, which maps each {@link Kind} onto a Vaadin
 * component. Keeping the carrier here lets the base own the component mapping so
 * the generated code stays declarative.
 * </p>
 *
 * {@snippet :
 *
 * ContentBlock heading = new ContentBlock(ContentBlock.Kind.HEADING, "Welcome");
 *
 * ContentBlock lede = new ContentBlock(ContentBlock.Kind.PARAGRAPH, "Build any app.");
 * }
 *
 * @param  kind the block kind
 * @param  text the block's text or markup
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
public record ContentBlock(Kind kind, String text) {

    /**
     * Canonical constructor validating the block kind and text.
     *
     * @param kind the block kind
     * @param text the block's text or markup
     */
    public ContentBlock {

        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(text, "text");
    }

    /**
     * The rendering kind of a {@link ContentBlock}.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum Kind {

        /** A section heading, rendered as an {@code H2}. */
        HEADING,

        /** A paragraph of plain text, rendered as a {@code Paragraph}. */
        PARAGRAPH,

        /** A raw HTML block, rendered verbatim through an {@code Html} component. */
        HTML
    }
}
