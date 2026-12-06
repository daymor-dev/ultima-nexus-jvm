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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.security.web.DefaultSecurityFilterChain;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.security.web.util.matcher.AnyRequestMatcher;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ServletCsrfProbe}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ServletCsrfProbeTest {

    /** The path the probe is asked about. */
    private static final String NOTES = "/api/notes";

    @Test
    @DisplayName("Should report the protection when the handling chain carries the anti-forgery filter")
    void shouldReportEnforcedWhenChainCarriesCsrfFilter() {

        // Arrange
        try (GenericApplicationContext context
            = contextWith(new FilterChainProxy(new DefaultSecurityFilterChain(AnyRequestMatcher.INSTANCE,
                new CsrfFilter(new HttpSessionCsrfTokenRepository()))))) {

            // Act
            final boolean enforced = ServletCsrfProbe.enforcedOn(context, NOTES);

            // Assert
            assertThat(enforced).isTrue();
        }
    }

    @Test
    @DisplayName("Should report no protection when the handling chain switched the anti-forgery filter off")
    void shouldReportNotEnforcedWhenChainHasNoCsrfFilter() {

        // Arrange
        try (GenericApplicationContext context
            = contextWith(new FilterChainProxy(new DefaultSecurityFilterChain(AnyRequestMatcher.INSTANCE)))) {

            // Act
            final boolean enforced = ServletCsrfProbe.enforcedOn(context, NOTES);

            // Assert
            assertThat(enforced).isFalse();
        }
    }

    @Test
    @DisplayName("Should report no protection when no security chain is installed")
    void shouldReportNotEnforcedWhenNoChainInstalled() {

        // Arrange
        try (GenericApplicationContext context = new GenericApplicationContext()) {

            context.refresh();

            // Act
            final boolean enforced = ServletCsrfProbe.enforcedOn(context, NOTES);

            // Assert
            assertThat(enforced).isFalse();
        }
    }

    private static GenericApplicationContext contextWith(final FilterChainProxy chains) {

        final GenericApplicationContext context = new GenericApplicationContext();
        context.registerBean(FilterChainProxy.class, () -> chains);
        context.refresh();
        return context;
    }
}
