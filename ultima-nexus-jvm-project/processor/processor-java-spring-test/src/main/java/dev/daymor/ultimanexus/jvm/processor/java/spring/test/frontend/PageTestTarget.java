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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.frontend;

import java.util.List;
import java.util.Objects;
import java.util.Set;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.PageDirective;

/**
 * The declared page a generated page test targets, and the artefacts the page
 * generator emitted for it.
 *
 * <p>
 * The page generator names its Vaadin view {@code {Page}View} and routes its htmx
 * controller under {@code /ui/{route}}, both in the declaration's
 * {@code .frontend} sub-package; this record derives the same names so the test
 * reaches exactly what the application generated.
 * </p>
 *
 * {@snippet :
 *
 * PageTestTarget page = new PageTestTarget("com.example", "LandingPage", directive, false);
 *
 * ClassName view = page.viewType();   // com.example.frontend.LandingPageView
 *
 * String path = page.htmxPath();      // /ui/welcome
 * }
 *
 * @param  packageName   the package of the {@code @GeneratePage} declaration
 * @param  simpleName    the simple name of the {@code @GeneratePage} declaration
 * @param  directive     the neutral page declaration
 * @param  needsDatabase whether the application the page runs in keeps a
 *                       relational store the test context must be given
 * @author               Malcolm Rozé
 * @since                0.9.0
 */
public record PageTestTarget(String packageName, String simpleName, PageDirective directive, boolean needsDatabase) {

    /** The htmx controller route prefix the page generator mounts every page under. */
    private static final String UI_PREFIX = "/ui/";

    /** The generated Vaadin page view suffix. */
    private static final String VIEW_SUFFIX = "View";

    /** The block kinds rendered as escaped text the test can compare as written. */
    private static final Set<String> TEXT_KINDS = Set.of("HEADING", "PARAGRAPH");

    /**
     * Canonical constructor rejecting missing components.
     *
     * @param packageName   the declaration package
     * @param simpleName    the declaration simple name
     * @param directive     the neutral page declaration
     * @param needsDatabase whether the application keeps a relational store
     */
    public PageTestTarget {

        Objects.requireNonNull(packageName, "packageName");
        Objects.requireNonNull(simpleName, "simpleName");
        Objects.requireNonNull(directive, "directive");
    }

    /**
     * Returns the generated Vaadin view of the page.
     *
     * {@snippet :
     *
     * ClassName view = page.viewType();
     * }
     *
     * @return the {@code {Page}View} class in the {@code .frontend} sub-package
     */
    public ClassName viewType() {

        return ClassName.get(packageName + FrontendTestClassNames.FRONTEND_SUBPACKAGE, simpleName + VIEW_SUFFIX);
    }

    /**
     * Returns the route the generated htmx controller serves the page on.
     *
     * {@snippet :
     *
     * String path = page.htmxPath();
     * }
     *
     * @return the {@code /ui/{route}} path
     */
    public String htmxPath() {

        final String route = directive.route();

        if (route.startsWith("/")) {

            return UI_PREFIX + route.substring(1);
        }
        return UI_PREFIX + route;
    }

    /**
     * Returns the text of every heading and paragraph block, in declaration
     * order. A raw-HTML block is left out: it renders as markup, not as the text
     * it was declared with.
     *
     * {@snippet :
     *
     * List<String> texts = page.texts();
     * }
     *
     * @return the declared text-block contents
     */
    public List<String> texts() {

        return directive.blocks()
            .stream()
            .filter(block -> TEXT_KINDS.contains(block.kind()))
            .map(PageDirective.Block::text)
            .toList();
    }
}
