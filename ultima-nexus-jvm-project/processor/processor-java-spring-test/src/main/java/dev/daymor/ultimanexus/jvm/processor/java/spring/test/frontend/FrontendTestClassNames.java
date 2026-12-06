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

import com.squareup.javapoet.ClassName;

/**
 * Centralised class names the generated frontend tests reference.
 *
 * <p>
 * These are the framework and rendering-backend types the emitted logic and
 * render tests assert against — the Vaadin {@code @Route}, the Spring stereotypes,
 * and the neutral data-accessor contract. Keeping the package-and-name pairs here
 * rather than inline follows the framework's code-generation import discipline.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FrontendTestClassNames {

    /** The JUnit Jupiter API package. */
    static final String JUNIT_API_PKG = "org.junit.jupiter.api";

    /** The Spring stereotype package. */
    static final String SPRING_STEREOTYPE_PKG = "org.springframework.stereotype";

    /** The data-accessor class-name suffix, also the framework contract's simple name. */
    static final String DATA_ACCESSOR_SIMPLE_NAME = "FrontendDataAccessor";

    /** The {@code value} annotation-member name. */
    static final String VALUE_MEMBER = "value";

    /** The Vaadin route annotation. */
    static final ClassName VAADIN_ROUTE = ClassName.get("com.vaadin.flow.router", "Route");

    /** The Vaadin UI, holding the page title the router records on navigation. */
    static final ClassName VAADIN_UI = ClassName.get("com.vaadin.flow.component", "UI");

    /** The Vaadin browserless Spring base class a render test extends. */
    static final ClassName SPRING_BROWSERLESS_TEST = ClassName.get("com.vaadin.browserless", "SpringBrowserlessTest");

    /** The framework's htmx page suite a generated page functional test implements. */
    static final ClassName FT_PAGE_HTMX_TEST
        = ClassName.get("dev.daymor.ultimanexus.jvm.test.functional.spring.frontend", "FTPageHtmxTest");

    /** The JUnit test annotation. */
    static final ClassName TEST = ClassName.get(JUNIT_API_PKG, "Test");

    /** The JUnit display-name annotation. */
    static final ClassName DISPLAY_NAME = ClassName.get(JUNIT_API_PKG, "DisplayName");

    /** The AssertJ assertions entry point. */
    static final ClassName ASSERTIONS = ClassName.get("org.assertj.core.api", "Assertions");

    /** The Spring component stereotype. */
    static final ClassName SPRING_COMPONENT = ClassName.get(SPRING_STEREOTYPE_PKG, "Component");

    /** The framework's rendered-controller marker, itself meta-annotated with {@code @Controller}. */
    static final ClassName HTMX_VIEW
        = ClassName.get("dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx", "HtmxView");

    /** The Spring request-mapping annotation. */
    static final ClassName REQUEST_MAPPING = ClassName.get("org.springframework.web.bind.annotation", "RequestMapping");

    /** The neutral frontend data-accessor contract. */
    static final ClassName FRONTEND_DATA_ACCESSOR
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.ui", DATA_ACCESSOR_SIMPLE_NAME);

    /** The frontend sub-package the generated views live in. */
    static final String FRONTEND_SUBPACKAGE = ".frontend";

    /** The list-view class-name suffix. */
    static final String LIST_VIEW_SUFFIX = "ListView";

    /** The form-view class-name suffix. */
    static final String FORM_VIEW_SUFFIX = "FormView";

    /** The htmx-controller class-name suffix. */
    static final String HTMX_CONTROLLER_SUFFIX = "HtmxController";

    /** The data-accessor class-name suffix. */
    static final String DATA_ACCESSOR_SUFFIX = DATA_ACCESSOR_SIMPLE_NAME;

    private FrontendTestClassNames() {

        // Not instantiable
    }
}
