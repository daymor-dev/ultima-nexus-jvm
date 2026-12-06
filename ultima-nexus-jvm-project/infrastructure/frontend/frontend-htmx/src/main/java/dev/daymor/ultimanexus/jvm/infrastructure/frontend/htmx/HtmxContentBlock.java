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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx;

import java.util.Objects;

/**
 * A single block of static content on an htmx content page — a heading, a
 * paragraph, or a raw HTML fragment.
 *
 * <p>
 * A generated {@code {Page}HtmxController} for a content page declares one of
 * these per block. The base support reads them to build the content model handed
 * to the shared Thymeleaf content fragment, so the fragment renders any content
 * page without page-specific templates.
 * </p>
 *
 * {@snippet :
 *
 * HtmxContentBlock heading = new HtmxContentBlock("HEADING", "Welcome");
 * }
 *
 * @param  kind the block-kind name ({@code HEADING}, {@code PARAGRAPH}, or
 *              {@code HTML})
 * @param  text the block's text or markup
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
public record HtmxContentBlock(String kind, String text) {

    /**
     * Canonical constructor validating the non-null components.
     *
     * @param kind the block-kind name
     * @param text the block's text or markup
     */
    public HtmxContentBlock {

        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(text, "text");
    }
}
