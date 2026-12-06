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
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import dev.daymor.ultimanexus.jvm.application.contract.logging.CorrelationKeys;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link MdcCorrelationIdFilter}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MdcCorrelationIdFilterTest {

    /** Inbound request-id header. */
    private static final String REQUEST_ID_HEADER = "X-Request-ID";

    /** W3C trace-context header name. */
    private static final String TRACEPARENT_HEADER = "traceparent";

    /** Sample request id. */
    private static final String CUSTOM_ID = "custom-1234";

    /** Sample trace-id segment of a W3C traceparent. */
    private static final String TRACE_ID = "0af7651916cd43dd8448eb211c80319c";

    /** Valid W3C traceparent value. */
    private static final String TRACEPARENT_VALUE = "00-" + TRACE_ID + "-b7ad6b7169203331-01";

    /** SUT-side logging context bound through the filter. */
    private final MdcLoggingContext loggingContext = new MdcLoggingContext();

    /** SUT — the once-per-request correlation-id filter. */
    private final MdcCorrelationIdFilter filter = new MdcCorrelationIdFilter(loggingContext);

    /** Clears SLF4J's MDC between tests so cross-test pollution cannot mask a regression. */
    @AfterEach
    void clearMdc() {

        MDC.clear();
    }

    @Test
    void shouldUseExplicitRequestIdHeader() throws ServletException, IOException {

        final HttpServletRequest request = mock(HttpServletRequest.class);
        final HttpServletResponse response = mock(HttpServletResponse.class);
        given(request.getHeader(REQUEST_ID_HEADER)).willReturn(CUSTOM_ID);

        filter.doFilter(request, response, mock(FilterChain.class));

        then(response).should().setHeader(REQUEST_ID_HEADER, CUSTOM_ID);
    }

    @Test
    void shouldFallBackToTraceparentTraceId() throws ServletException, IOException {

        final HttpServletRequest request = mock(HttpServletRequest.class);
        final HttpServletResponse response = mock(HttpServletResponse.class);
        given(request.getHeader(TRACEPARENT_HEADER)).willReturn(TRACEPARENT_VALUE);
        final AtomicReference<String> captured = new AtomicReference<>();
        final FilterChain chain = (req, resp) -> captured.set(loggingContext.get(CorrelationKeys.REQUEST_ID));

        filter.doFilter(request, response, chain);

        assertThat(captured.get()).isEqualTo(TRACE_ID);
        then(response).should().setHeader(REQUEST_ID_HEADER, TRACE_ID);
    }

    @Test
    void shouldGenerateUuidWhenNoCorrelationHeaderPresent() throws ServletException, IOException {

        final HttpServletRequest request = mock(HttpServletRequest.class);
        final HttpServletResponse response = mock(HttpServletResponse.class);
        final AtomicReference<String> captured = new AtomicReference<>();
        final FilterChain chain = (req, resp) -> captured.set(loggingContext.get(CorrelationKeys.REQUEST_ID));

        filter.doFilter(request, response, chain);

        assertThat(captured.get()).isNotBlank();
        assertThat(UUID.fromString(captured.get())).isNotNull();
    }

    @Test
    void shouldClearLoggingContextAfterChain() throws ServletException, IOException {

        final HttpServletRequest request = mock(HttpServletRequest.class);
        final HttpServletResponse response = mock(HttpServletResponse.class);
        given(request.getHeader(REQUEST_ID_HEADER)).willReturn(CUSTOM_ID);

        filter.doFilter(request, response, (req, resp) -> {

            // No-op chain body; the filter's finally must still clear the context
        });

        assertThat(loggingContext.get(CorrelationKeys.REQUEST_ID)).isNull();
    }

    @Test
    void shouldClearLoggingContextEvenWhenChainThrows() {

        final HttpServletRequest request = mock(HttpServletRequest.class);
        final HttpServletResponse response = mock(HttpServletResponse.class);
        final FilterChain chain = (req, resp) -> {

            throw new IllegalStateException("downstream failure");
        };

        assertThatThrownBy(() -> filter.doFilter(request, response, chain)).isInstanceOf(IllegalStateException.class);

        assertThat(loggingContext.get(CorrelationKeys.REQUEST_ID)).isNull();
    }

    @Test
    void shouldGenerateUuidWhenTraceparentTraceIdSegmentIsBlank() throws ServletException, IOException {

        // Arrange — traceparent has the required 4 dash-separated
        // segments but the trace-id slot is empty whitespace; the
        // filter must fall through to UUID generation rather than
        // bind a blank correlation id (which would short-circuit
        // every downstream log MDC lookup).
        final HttpServletRequest request = mock(HttpServletRequest.class);
        final HttpServletResponse response = mock(HttpServletResponse.class);
        given(request.getHeader(TRACEPARENT_HEADER)).willReturn("00- -b7ad6b7169203331-01");
        final AtomicReference<String> captured = new AtomicReference<>();
        final FilterChain chain = (req, resp) -> captured.set(loggingContext.get(CorrelationKeys.REQUEST_ID));

        filter.doFilter(request, response, chain);

        assertThat(captured.get()).isNotBlank();
        assertThat(UUID.fromString(captured.get())).isNotNull();
    }
}
