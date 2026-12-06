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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.logging;

import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.logging.CorrelationKeys;

/**
 * Reactive filter that binds a per-request correlation id onto the Reactor
 * context, so every log record emitted while the request is in flight carries
 * {@link CorrelationKeys#REQUEST_ID http.request.id} no matter which thread
 * emits it.
 *
 * <p>
 * The id is resolved exactly as on the servlet stack: the caller's
 * {@code X-Request-ID} header when it supplied one, otherwise the trace-id
 * segment of a W3C {@code traceparent} header so an upstream-issued trace is
 * preserved rather than forked, and otherwise a fresh server-side UUID. It is
 * echoed back on the response under {@code X-Request-ID} so the caller can
 * correlate.
 * </p>
 *
 * <p>
 * Where this filter departs from its servlet peer is where it has to: there is
 * no request thread to bind to. The id is written into the Reactor context,
 * which is the only thing that travels with a reactive request across the
 * event-loop threads and scheduler hand-offs it may pass through. Making it
 * visible to plain {@code log.info(...)} calls — which read a thread-local —
 * is the job of {@link CorrelationIdThreadLocalAccessor}, registered
 * alongside this filter. There is correspondingly nothing to clear on the way
 * out: the context is per-request and is discarded with it, so no pooled
 * thread can leak the previous request's id.
 * </p>
 *
 * <p>
 * The filter runs at {@link Ordered#HIGHEST_PRECEDENCE} so the id is in place
 * before any other filter, handler, or error path can log.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    CorrelationIdThreadLocalAccessor
 * @see    CorrelationKeys
 * @since  0.9.0
 */
public final class ReactiveCorrelationIdFilter implements WebFilter, Ordered {

    /** Standard inbound request-id header. */
    public static final String REQUEST_ID_HEADER = "X-Request-ID";

    /** W3C trace-context header. */
    public static final String TRACEPARENT_HEADER = "traceparent";

    /** Index of the trace-id segment inside a traceparent value. */
    private static final int TRACEPARENT_TRACE_ID_INDEX = 1;

    /** Minimum number of dash-separated segments in a valid traceparent. */
    private static final int TRACEPARENT_MIN_SEGMENTS = 4;

    @Override
    public int getOrder() {

        return HIGHEST_PRECEDENCE;
    }

    @Override
    public Mono<Void> filter(final ServerWebExchange exchange, final WebFilterChain chain) {

        final String requestId = resolveRequestId(exchange.getRequest().getHeaders());
        exchange.getResponse().getHeaders().set(REQUEST_ID_HEADER, requestId);

        return chain.filter(exchange)
            .contextWrite(context -> context.put(CorrelationIdThreadLocalAccessor.CONTEXT_KEY, requestId));
    }

    private static String resolveRequestId(final HttpHeaders headers) {

        final String explicit = trimToNull(headers.getFirst(REQUEST_ID_HEADER));

        if (explicit != null) {

            return explicit;
        }
        final String traceId = parseTraceparent(headers.getFirst(TRACEPARENT_HEADER));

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
