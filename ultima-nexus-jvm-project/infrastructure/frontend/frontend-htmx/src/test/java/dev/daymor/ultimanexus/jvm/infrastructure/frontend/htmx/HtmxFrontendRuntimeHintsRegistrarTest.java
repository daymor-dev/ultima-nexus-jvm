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

import org.junit.jupiter.api.Test;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.predicate.RuntimeHintsPredicates;
import org.springframework.core.io.ClassPathResource;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiAttachment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies {@link HtmxFrontendRuntimeHintsRegistrar} registers the framework's
 * own templates, stylesheet and text bundle.
 *
 * <p>
 * Regression here surfaces only in a native image: Thymeleaf builds a template
 * path from a view name and the bundle is resolved through a message basename,
 * neither of which the closed-world analysis can see, so an unregistered
 * resource is absent from the image and the page renders as a
 * template-not-found error while every JVM test stays green.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HtmxFrontendRuntimeHintsRegistrarTest {

    /** One representative template; the hint is a pattern over all of them. */
    private static final String LAYOUT = "templates/ultima-nexus-frontend/layout.html";

    /** The stylesheet the layout links. */
    private static final String STYLESHEET = "static/ultima-nexus-frontend/structure.css";

    /** The default text bundle. */
    private static final String MESSAGES = "ultima-nexus-messages.properties";

    /** Fresh hints container exercised per test. */
    private final RuntimeHints hints = new RuntimeHints();

    /** Registrar under test. */
    private final HtmxFrontendRuntimeHintsRegistrar registrar = new HtmxFrontendRuntimeHintsRegistrar();

    @Test
    void shouldRegisterTheTemplatesTheViewNamesResolveTo() {

        // Arrange / Act
        registrar.registerHints(hints, Thread.currentThread().getContextClassLoader());

        // Assert
        assertThat(RuntimeHintsPredicates.resource().forResource(LAYOUT)).accepts(hints);
    }

    @Test
    void shouldRegisterTheStylesheetAndTheTextBundle() {

        // Arrange / Act
        registrar.registerHints(hints, Thread.currentThread().getContextClassLoader());

        // Assert
        assertThat(RuntimeHintsPredicates.resource().forResource(STYLESHEET)).accepts(hints);
        assertThat(RuntimeHintsPredicates.resource().forResource(MESSAGES)).accepts(hints);
    }

    @Test
    void shouldLetTemplatesReadTheObjectsTheModelCarries() {

        // Arrange / Act
        registrar.registerHints(hints, Thread.currentThread().getContextClassLoader());

        // Assert
        assertThat(RuntimeHintsPredicates.reflection().onMethodInvocation(UiAttachment.class, "acceptAttribute"))
            .accepts(hints);
        assertThat(RuntimeHintsPredicates.reflection().onMethodInvocation(HtmxNavEntry.class, "path")).accepts(hints);
    }

    @Test
    void shouldRegisterOnlyPathsPresentOnTheClasspath() {

        // Arrange -- a hint naming a path that does not exist registers nothing useful and would
        // still satisfy the assertions above, so each path is checked against the real jar.

        // Act / Assert
        assertThat(new ClassPathResource(LAYOUT).exists()).isTrue();
        assertThat(new ClassPathResource(STYLESHEET).exists()).isTrue();
        assertThat(new ClassPathResource(MESSAGES).exists()).isTrue();
    }
}
