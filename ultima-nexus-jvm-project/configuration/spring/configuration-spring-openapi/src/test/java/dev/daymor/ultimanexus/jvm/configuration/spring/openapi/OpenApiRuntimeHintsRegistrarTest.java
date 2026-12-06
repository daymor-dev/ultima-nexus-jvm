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

package dev.daymor.ultimanexus.jvm.configuration.spring.openapi;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;
import org.junit.jupiter.api.Test;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.predicate.ReflectionHintsPredicates;
import org.springframework.aot.hint.predicate.RuntimeHintsPredicates;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.deprecation.DeprecatedApi;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the {@link OpenApiRuntimeHintsRegistrar} registers every
 * type the framework constructs or reads reflectively at runtime.
 *
 * @author Malcolm Rozé
 */
class OpenApiRuntimeHintsRegistrarTest {

    /** Fresh hints container exercised per test. */
    private final RuntimeHints hints = new RuntimeHints();

    /** Registrar under test. */
    private final OpenApiRuntimeHintsRegistrar registrar = new OpenApiRuntimeHintsRegistrar();

    @Test
    void shouldRegisterSwaggerModelTypesWithConstructorsAndPublicMethods() {

        registrar.registerHints(hints, null);

        final ReflectionHintsPredicates predicates = RuntimeHintsPredicates.reflection();
        assertThat(predicates.onType(OpenAPI.class)
            .withMemberCategories(MemberCategory.INVOKE_PUBLIC_METHODS, MemberCategory.INVOKE_DECLARED_CONSTRUCTORS))
            .accepts(hints);
        assertThat(predicates.onType(Info.class)
            .withMemberCategories(MemberCategory.INVOKE_PUBLIC_METHODS, MemberCategory.INVOKE_DECLARED_CONSTRUCTORS))
            .accepts(hints);
        assertThat(predicates.onType(Contact.class)
            .withMemberCategories(MemberCategory.INVOKE_PUBLIC_METHODS, MemberCategory.INVOKE_DECLARED_CONSTRUCTORS))
            .accepts(hints);
        assertThat(predicates.onType(License.class)
            .withMemberCategories(MemberCategory.INVOKE_PUBLIC_METHODS, MemberCategory.INVOKE_DECLARED_CONSTRUCTORS))
            .accepts(hints);
        assertThat(predicates.onType(Server.class)
            .withMemberCategories(MemberCategory.INVOKE_PUBLIC_METHODS, MemberCategory.INVOKE_DECLARED_CONSTRUCTORS))
            .accepts(hints);
    }

    @Test
    void shouldRegisterDeprecatedApiAnnotationDeclaredMethods() {

        registrar.registerHints(hints, null);

        assertThat(RuntimeHintsPredicates.reflection()
            .onType(DeprecatedApi.class)
            .withMemberCategory(MemberCategory.INVOKE_DECLARED_METHODS)).accepts(hints);
    }

    @Test
    void shouldRegisterTheReactiveDeprecatedApiAnnotationToo() {

        registrar.registerHints(hints, null);

        assertThat(RuntimeHintsPredicates.reflection()
            .onType(dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.deprecation.DeprecatedApi.class)
            .withMemberCategory(MemberCategory.INVOKE_DECLARED_METHODS)).accepts(hints);
    }

    @Test
    void shouldRegisterNothingForMarkerOffTheClasspath() {

        final ClassLoader withoutMarkers = new ClassLoader(null) {};

        registrar.registerHints(hints, withoutMarkers);

        assertThat(RuntimeHintsPredicates.reflection().onType(DeprecatedApi.class)).rejects(hints);
    }
}
