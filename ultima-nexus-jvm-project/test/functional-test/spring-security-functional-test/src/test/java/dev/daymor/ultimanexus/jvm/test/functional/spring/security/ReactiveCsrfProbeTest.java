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

package dev.daymor.ultimanexus.jvm.test.functional.spring.security;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.security.web.server.MatcherSecurityWebFilterChain;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.csrf.CsrfWebFilter;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatchers;
import org.springframework.web.server.WebFilter;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveCsrfProbe}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveCsrfProbeTest {

    /** The path the probe is asked about. */
    private static final String NOTES = "/api/notes";

    @Test
    @DisplayName("Should report the protection when the matching chain carries the anti-forgery filter")
    void shouldReportEnforcedWhenChainCarriesCsrfFilter() {

        // Arrange
        try (GenericApplicationContext context = contextWith(
            new MatcherSecurityWebFilterChain(ServerWebExchangeMatchers.anyExchange(), List.of(new CsrfWebFilter())))) {

            // Act
            final boolean enforced = ReactiveCsrfProbe.enforcedOn(context, NOTES);

            // Assert
            assertThat(enforced).isTrue();
        }
    }

    @Test
    @DisplayName("Should report no protection when the matching chain switched the anti-forgery filter off")
    void shouldReportNotEnforcedWhenChainHasNoCsrfFilter() {

        // Arrange
        final WebFilter passThrough = (exchange, next) -> next.filter(exchange);

        try (GenericApplicationContext context = contextWith(
            new MatcherSecurityWebFilterChain(ServerWebExchangeMatchers.anyExchange(), List.of(passThrough)))) {

            // Act
            final boolean enforced = ReactiveCsrfProbe.enforcedOn(context, NOTES);

            // Assert
            assertThat(enforced).isFalse();
        }
    }

    private static GenericApplicationContext contextWith(final SecurityWebFilterChain chain) {

        final GenericApplicationContext context = new GenericApplicationContext();
        context.registerBean(SecurityWebFilterChain.class, () -> chain);
        context.refresh();
        return context;
    }
}
