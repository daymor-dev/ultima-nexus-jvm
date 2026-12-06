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
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link PageDirective}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PageDirectiveTest {

    /** The sample page route used across the cases. */
    private static final String ROUTE = "home";

    /** The sample page title used across the cases. */
    private static final String TITLE = "Home";

    /** The Vaadin backend key. */
    private static final String VAADIN = "vaadin";

    /** The htmx backend key. */
    private static final String HTMX = "htmx";

    /** The heading block-kind name. */
    private static final String HEADING = "HEADING";

    /** The paragraph block-kind name. */
    private static final String PARAGRAPH = "PARAGRAPH";

    /** A sample heading block text. */
    private static final String HEADING_TEXT = "Welcome";

    @Test
    void shouldNotBeDashboardWhenNoEntitiesNamed() {

        final PageDirective directive = new PageDirective(ROUTE, TITLE, List.of(), List.of(), List.of());

        assertThat(directive.isDashboard()).as("a content page names no entities").isFalse();
    }

    @Test
    void shouldBeDashboardWhenEntitiesNamed() {

        final PageDirective directive = new PageDirective(ROUTE, TITLE, List.of(), List.of("Note"), List.of());

        assertThat(directive.isDashboard()).as("a page naming an entity is a dashboard").isTrue();
    }

    @Test
    void shouldEmitForEveryBackendWhenNoneNamed() {

        final PageDirective directive = new PageDirective(ROUTE, TITLE, List.of(), List.of(), List.of());

        assertThat(directive.emitsFor(VAADIN)).as("vaadin emits").isTrue();
        assertThat(directive.emitsFor(HTMX)).as("htmx emits").isTrue();
    }

    @Test
    void shouldEmitOnlyForNamedBackendWhenRestricted() {

        final PageDirective directive = new PageDirective(ROUTE, TITLE, List.of(), List.of(), List.of(VAADIN));

        assertThat(directive.emitsFor(VAADIN)).as("named backend emits").isTrue();
        assertThat(directive.emitsFor(HTMX)).as("unnamed backend is skipped").isFalse();
    }

    @Test
    void shouldDefensivelyCopyBlocksSoExternalMutationDoesNotLeak() {

        final List<PageDirective.Block> mutable = new ArrayList<>();
        mutable.add(new PageDirective.Block(HEADING, HEADING_TEXT));
        final PageDirective directive = new PageDirective(ROUTE, TITLE, mutable, List.of(), List.of());

        mutable.add(new PageDirective.Block(PARAGRAPH, "Leaked"));

        assertThat(directive.blocks()).as("external mutation does not leak").hasSize(1);
    }

    @Test
    void shouldPreserveBlockOrderWhenBuilt() {

        final PageDirective.Block heading = new PageDirective.Block(HEADING, HEADING_TEXT);
        final PageDirective.Block body = new PageDirective.Block(PARAGRAPH, "Body");
        final PageDirective directive = new PageDirective(ROUTE, TITLE, List.of(heading, body), List.of(), List.of());

        assertThat(directive.blocks()).as("blocks keep declaration order").containsExactly(heading, body);
    }

    @Test
    void shouldRejectNullRoute() {

        assertThatThrownBy(() -> new PageDirective(null, TITLE, List.of(), List.of(), List.of()))
            .as("null route rejected")
            .isInstanceOf(NullPointerException.class);
    }
}
