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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares a page that is not derived from a single entity — a landing page, an
 * about page, or a dashboard composing several entities.
 *
 * <p>
 * {@link GenerateFrontend} covers the entity-derived path: one entity becomes a
 * list page and a form page. {@code @GeneratePage} covers the page-declared
 * path, where the page is the unit rather than the entity. A declared page may
 * hold arbitrary {@link #content() content blocks} (a landing or content page
 * that binds to no entity), embed the list views of one or more
 * {@link #entities() entities} (a dashboard), or both. The framework generates
 * the page onto every frontend backend on the classpath, honouring the same
 * neutral, vendor-free contracts as the entity-derived path.
 * </p>
 *
 * <p>
 * Applied to any marker type — a small empty record whose only role is to carry
 * this declaration. Both backends render every declared page. Vaadin embeds each
 * entity's generated list-view component; htmx, having no component model,
 * renders each embedded entity's rows into the same response, and its sections
 * link through to the entity's own page rather than repeating that page's
 * per-row controls.
 * </p>
 *
 * {@snippet :
 * // An entity-less landing page
 * @GeneratePage(route = "/", title = "Home", content = {
 *     @GeneratePage.ContentBlock(kind = PageContentKind.HEADING, text = "Welcome"),
 *     @GeneratePage.ContentBlock(kind = PageContentKind.PARAGRAPH, text = "Build any app.")
 * })
 * public record HomePage() {}
 *
 * // A dashboard composing two entities' list views
 * @GeneratePage(route = "dashboard", title = "Dashboard", entities = {
 *     Note.class, Gadget.class
 * })
 * public record Dashboard() {}
 * }
 *
 * @author Malcolm Rozé
 * @see    GenerateFrontend
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface GeneratePage {

    /**
     * The route the page is served at. Required — a declared page has no entity
     * to derive a route from.
     *
     * @return the page route (for example {@code "/"} or {@code "dashboard"}).
     */
    String route();

    /**
     * The page title, shown in navigation and as the browser tab title.
     *
     * @return the page title.
     */
    String title();

    /**
     * The static content blocks rendered on the page, in order. Empty for a pure
     * dashboard that only embeds entity views.
     *
     * @return the content blocks, or an empty array for none.
     */
    ContentBlock[] content() default {};

    /**
     * The entities whose list views this page embeds, in order — the multi-entity
     * dashboard path. Each entity must carry {@link GenerateFrontend}. Empty for a
     * pure content page.
     *
     * @return the embedded entity types, or an empty array for none.
     */
    Class<?>[] entities() default {};

    /**
     * The frontend backends that emit this page, named by their keys (for example
     * {@code "vaadin"}, {@code "htmx"}). Defaults to an empty array, which emits
     * for every frontend renderer present on the classpath.
     *
     * @return the selected backend keys, or an empty array to emit for all.
     */
    String[] backends() default {};

    /**
     * A single block of static content on a declared page.
     *
     * @author Malcolm Rozé
     * @see    GeneratePage
     * @since  0.9.0
     */
    @interface ContentBlock {

        /**
         * The block kind, selecting how each backend renders the {@link #text()}.
         *
         * @return the block kind.
         */
        PageContentKind kind();

        /**
         * The block's text or, for {@link PageContentKind#HTML}, its raw markup.
         *
         * @return the block content.
         */
        String text();
    }
}
