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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.logging;

import java.io.IOException;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import dev.daymor.ultimanexus.jvm.application.contract.logging.CorrelationKeys;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link MdcUserContextFilter}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MdcUserContextFilterTest {

    /** Sample authenticated principal name. */
    private static final String USER_NAME = "acme-operator";

    /** Sample request id bound by a sibling filter, asserted to survive this filter. */
    private static final String REQUEST_ID = "req-1";

    /** SUT-side logging context bound through the filter. */
    private final MdcLoggingContext loggingContext = new MdcLoggingContext();

    /** Mocked vendor-neutral accessor for the current principal. */
    private final SecurityContextAccessor accessor = mock(SecurityContextAccessor.class);

    /** SUT — the once-per-request authenticated-user MDC filter. */
    private final MdcUserContextFilter filter = new MdcUserContextFilter(loggingContext, accessor);

    /** Clears SLF4J's MDC between tests so cross-test pollution cannot mask a regression. */
    @AfterEach
    void clearMdc() {

        MDC.clear();
    }

    @Test
    void shouldBindPrincipalNameWhenAuthenticated() throws ServletException, IOException {

        final HttpServletRequest request = mock(HttpServletRequest.class);
        final HttpServletResponse response = mock(HttpServletResponse.class);
        given(accessor.currentPrincipal()).willReturn(Optional.of(principal(USER_NAME)));
        final AtomicReference<String> captured = new AtomicReference<>();
        final FilterChain chain = (req, resp) -> captured.set(loggingContext.get(CorrelationKeys.USER));

        filter.doFilter(request, response, chain);

        assertThat(captured.get()).isEqualTo(USER_NAME);
    }

    @Test
    void shouldNotBindUserWhenAnonymous() throws ServletException, IOException {

        final HttpServletRequest request = mock(HttpServletRequest.class);
        final HttpServletResponse response = mock(HttpServletResponse.class);
        given(accessor.currentPrincipal()).willReturn(Optional.empty());
        final AtomicReference<String> captured = new AtomicReference<>();
        final FilterChain chain = (req, resp) -> captured.set(loggingContext.get(CorrelationKeys.USER));

        filter.doFilter(request, response, chain);

        assertThat(captured.get()).isNull();
    }

    @Test
    void shouldUnbindOnlyItsOwnKeyAfterChain() throws ServletException, IOException {

        final HttpServletRequest request = mock(HttpServletRequest.class);
        final HttpServletResponse response = mock(HttpServletResponse.class);
        given(accessor.currentPrincipal()).willReturn(Optional.of(principal(USER_NAME)));
        loggingContext.bind(CorrelationKeys.REQUEST_ID, REQUEST_ID);

        filter.doFilter(request, response, mock(FilterChain.class));

        assertThat(loggingContext.get(CorrelationKeys.USER)).isNull();
        assertThat(loggingContext.get(CorrelationKeys.REQUEST_ID)).isEqualTo(REQUEST_ID);
    }

    @Test
    void shouldUnbindUserEvenWhenChainThrows() {

        final HttpServletRequest request = mock(HttpServletRequest.class);
        final HttpServletResponse response = mock(HttpServletResponse.class);
        given(accessor.currentPrincipal()).willReturn(Optional.of(principal(USER_NAME)));
        final FilterChain chain = (req, resp) -> {

            throw new ServletException("boom");
        };

        assertThatThrownBy(() -> filter.doFilter(request, response, chain)).isInstanceOf(ServletException.class);
        assertThat(loggingContext.get(CorrelationKeys.USER)).isNull();
    }

    private static Principal principal(final String name) {

        return new Principal(name, name, Set.of("USER"), Map.of());
    }
}
