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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception;

import java.net.URI;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.ProblemType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests {@link ProblemTypeResolver}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ProblemTypeResolverTest {

    /** Sample base URI with a trailing slash. */
    private static final String BASE = "https://docs.example.com/errors/";

    /** Same base URI without a trailing slash. */
    private static final String BASE_NO_SLASH = "https://docs.example.com/errors";

    /** Expected absolute URI produced by composing BASE with the test slug. */
    private static final String EXPECTED = "https://docs.example.com/errors/widget-validation";

    @Test
    void shouldReturnNullWhenNoBaseUriConfigured() {

        final ProblemTypeResolver resolver = new ProblemTypeResolver(ErrorResponseProperties.DEFAULTS);

        assertThat(resolver.resolve(WidgetRequest.class)).isNull();
    }

    @Test
    void shouldReturnNullWhenCarrierLacksAnnotation() {

        final ProblemTypeResolver resolver = new ProblemTypeResolver(new ErrorResponseProperties(BASE));

        assertThat(resolver.resolve(PlainRequest.class)).isNull();
    }

    @Test
    void shouldReturnNullWhenCarrierIsNull() {

        final ProblemTypeResolver resolver = new ProblemTypeResolver(new ErrorResponseProperties(BASE));

        assertThat(resolver.resolve((Class<?>) null)).isNull();
    }

    @Test
    void shouldComposeAbsoluteUriFromAnnotationWhenBaseUriEndsWithSlash() {

        final ProblemTypeResolver resolver = new ProblemTypeResolver(new ErrorResponseProperties(BASE));

        assertThat(resolver.resolve(WidgetRequest.class)).isEqualTo(URI.create(EXPECTED));
    }

    @Test
    void shouldComposeAbsoluteUriFromAnnotationWhenBaseUriOmitsTrailingSlash() {

        final ProblemTypeResolver resolver = new ProblemTypeResolver(new ErrorResponseProperties(BASE_NO_SLASH));

        assertThat(resolver.resolve(WidgetRequest.class)).isEqualTo(URI.create(EXPECTED));
    }

    @Test
    void shouldReturnNullForBlankSlug() {

        final ProblemTypeResolver resolver = new ProblemTypeResolver(new ErrorResponseProperties(BASE));

        assertThat(resolver.resolve(" ")).isNull();
    }

    @ProblemType("widget-validation")
    private record WidgetRequest(String name) {}

    private record PlainRequest(String name) {}
}
