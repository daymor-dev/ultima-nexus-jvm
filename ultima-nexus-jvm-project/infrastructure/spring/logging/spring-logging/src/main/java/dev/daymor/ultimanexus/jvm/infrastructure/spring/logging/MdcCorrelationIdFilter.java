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

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;
import org.springframework.web.filter.OncePerRequestFilter;

import dev.daymor.ultimanexus.jvm.application.contract.logging.CorrelationKeys;
import dev.daymor.ultimanexus.jvm.application.contract.logging.LoggingContext;

/**
 * Servlet filter that binds a per-request correlation id onto the
 * shared {@link LoggingContext} so every log record emitted during
 * the request carries
 * {@link CorrelationKeys#REQUEST_ID http.request.id}.
 *
 * <p>
 * The id is read from the standard {@code X-Request-ID} header
 * when the caller supplied one, falls back to the {@code trace-id}
 * portion of a W3C {@code traceparent} header when present (so
 * upstream-issued trace identifiers are preserved without a new
 * fan-out id), and is otherwise generated server-side as a UUID.
 * The same id is echoed back on the response under
 * {@code X-Request-ID} so the caller can correlate.
 * </p>
 *
 * <p>
 * The filter always clears the {@link LoggingContext} on the way
 * out (in a {@code finally} block) so a pooled servlet thread does
 * not leak the prior request's bindings into a subsequent request.
 * The multi-tenancy and tracing support layer
 * extra correlation keys onto the same context; they are removed
 * by the shared {@link LoggingContext#clear()} call.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    LoggingContext
 * @see    CorrelationKeys
 * @since  0.9.0
 */
public final class MdcCorrelationIdFilter extends OncePerRequestFilter {

    /** Standard inbound request-id header. */
    public static final String REQUEST_ID_HEADER = "X-Request-ID";

    /** W3C trace-context header. */
    public static final String TRACEPARENT_HEADER = "traceparent";

    /** Index of the trace-id segment inside a traceparent value. */
    private static final int TRACEPARENT_TRACE_ID_INDEX = 1;

    /** Minimum number of dash-separated segments in a valid traceparent. */
    private static final int TRACEPARENT_MIN_SEGMENTS = 4;

    /** The shared logging context binding correlation keys to MDC. */
    private final LoggingContext loggingContext;

    /**
     * Creates the filter wired with the logging context the request
     * id should be bound onto.
     *
     * @param loggingContext the shared logging context.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "LoggingContext is an injected singleton shared bean, not encapsulated state.")
    public MdcCorrelationIdFilter(final LoggingContext loggingContext) {

        super();
        this.loggingContext = loggingContext;
    }

    @Override
    @SuppressWarnings("checkstyle:RightCurly")
    protected void doFilterInternal(
        final HttpServletRequest request, final HttpServletResponse response, final FilterChain filterChain)
        throws ServletException, IOException {

        final String requestId = resolveRequestId(request);
        loggingContext.bind(CorrelationKeys.REQUEST_ID, requestId);
        response.setHeader(REQUEST_ID_HEADER, requestId);

        try {

            filterChain.doFilter(request, response);
        } finally {

            loggingContext.clear();
        }
    }

    private static String resolveRequestId(final HttpServletRequest request) {

        final String explicit = trimToNull(request.getHeader(REQUEST_ID_HEADER));

        if (explicit != null) {

            return explicit;
        }
        final String traceId = parseTraceparent(request.getHeader(TRACEPARENT_HEADER));

        if (traceId != null) {

            return traceId;
        }
        return UUID.randomUUID().toString();
    }

    private static @Nullable String trimToNull(final @Nullable String value) {

        if (value == null) {

            return null;
        }
        final String trimmed = value.trim();

        if (trimmed.isEmpty()) {

            return null;
        }
        return trimmed;
    }

    private static @Nullable String parseTraceparent(final @Nullable String header) {

        final String trimmed = trimToNull(header);

        if (trimmed == null) {

            return null;
        }
        final String[] parts = trimmed.split("-");

        if (parts.length < TRACEPARENT_MIN_SEGMENTS) {

            return null;
        }
        return trimToNull(parts[TRACEPARENT_TRACE_ID_INDEX]);
    }
}
