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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * The neutral reading of a {@code @GeneratePage} declaration — a page that is not
 * derived from a single entity.
 *
 * <p>
 * A declared page holds ordered {@link Block content blocks} (a landing or
 * content page), embeds the list views of one or more {@link #entityRefs()
 * entities} (a dashboard), or both. The {@code dataAccess} enum-constant name is
 * kept as a string so no annotation type leaks into the neutral layer; an empty
 * {@code backends} list emits for every frontend renderer present.
 * </p>
 *
 * {@snippet :
 * PageDirective page = SourcePageDirectiveReader.read(generatePageAnnotation);
 *
 * if (page.isDashboard()) {
 *
 *     // embed each entityRef's list view
 * }
 * }
 *
 * @param  route      the page route.
 * @param  title      the page title.
 * @param  blocks     the ordered content blocks, empty for a pure dashboard.
 * @param  entityRefs the simple names of the embedded entities, empty for a pure
 *                    content page.
 * @param  backends   the selected backend keys, empty to emit for all present.
 * @author            Malcolm Rozé
 * @see               SourcePageDirectiveReader
 * @since             0.9.0
 */
public record PageDirective(
    String route, String title, List<Block> blocks, List<String> entityRefs, List<String> backends) {

    /**
     * Canonical constructor enforcing non-null components and defensively copying
     * the list components while preserving their order.
     *
     * @param route      the page route.
     * @param title      the page title.
     * @param blocks     the ordered content blocks.
     * @param entityRefs the embedded entities' simple names.
     * @param backends   the selected backend keys.
     */
    public PageDirective {

        Objects.requireNonNull(route, "route");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(blocks, "blocks");
        Objects.requireNonNull(entityRefs, "entityRefs");
        Objects.requireNonNull(backends, "backends");
        blocks = Collections.unmodifiableList(new ArrayList<>(blocks));
        entityRefs = Collections.unmodifiableList(new ArrayList<>(entityRefs));
        backends = Collections.unmodifiableList(new ArrayList<>(backends));
    }

    /**
     * Returns whether this page embeds one or more entity list views.
     *
     * @return {@code true} when the page names at least one entity.
     */
    public boolean isDashboard() {

        return !entityRefs.isEmpty();
    }

    /**
     * Returns whether the given backend key should emit this page.
     *
     * @param  backendKey the renderer key, for example {@code "vaadin"}.
     * @return            {@code true} when no backends are named (emit for all)
     *                    or the key is among the selected backends.
     */
    public boolean emitsFor(final String backendKey) {

        return backends.isEmpty() || backends.contains(backendKey);
    }

    /**
     * A single content block on a declared page — a heading, a paragraph, or a
     * raw HTML fragment.
     *
     * @param  kind the block-kind enum-constant name ({@code HEADING},
     *              {@code PARAGRAPH}, or {@code HTML}).
     * @param  text the block's text or markup.
     * @author      Malcolm Rozé
     * @since       0.9.0
     */
    public record Block(String kind, String text) {

        /**
         * Canonical constructor enforcing non-null components.
         *
         * @param kind the block-kind enum-constant name.
         * @param text the block's text or markup.
         */
        public Block {

            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(text, "text");
        }
    }
}
