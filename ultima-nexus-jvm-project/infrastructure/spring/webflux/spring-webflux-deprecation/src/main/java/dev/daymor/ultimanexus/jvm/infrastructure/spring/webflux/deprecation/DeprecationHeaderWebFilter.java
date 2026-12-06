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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.deprecation;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.reactive.HandlerMapping;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * Stamps the RFC 9745 {@code Deprecation}, RFC 8594 {@code Sunset} and RFC 8288
 * {@code Link; rel="successor-version"} headers on the response of a handler carrying {@link DeprecatedApi}.
 *
 * <p>
 * The reactive peer of the servlet stack's {@code HandlerInterceptor}, which a WebFlux dispatcher never calls. The
 * handler is resolved through the same {@link HandlerMapping} the dispatcher uses, so the marker read here is the
 * one on the controller that will serve the request. The headers are advisory: an annotation value that is not an
 * ISO-8601 date is dropped and the request proceeds.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    DeprecatedApi
 * @since  0.9.0
 */
public class DeprecationHeaderWebFilter implements WebFilter {

    /** The RFC 9745 header. */
    public static final String DEPRECATION_HEADER = "Deprecation";

    /** The RFC 8594 header. */
    public static final String SUNSET_HEADER = "Sunset";

    /** The RFC 8288 header. */
    public static final String LINK_HEADER = HttpHeaders.LINK;

    /** The RFC 9110 IMF-fixdate layout. */
    private static final DateTimeFormatter IMF_FIXDATE
        = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.ROOT);

    /** Resolves the handler that will serve the request. */
    private final HandlerMapping handlerMapping;

    /**
     * Creates the filter.
     *
     * @param mapping the mapping the dispatcher resolves handlers with.
     */
    public DeprecationHeaderWebFilter(final HandlerMapping mapping) {

        this.handlerMapping = Objects.requireNonNull(mapping, "mapping");
    }

    @Override
    public Mono<Void> filter(final ServerWebExchange exchange, final WebFilterChain chain) {

        return handlerMapping.getHandler(exchange)
            .doOnNext(handler -> stamp(handler, exchange))
            .then(Mono.defer(() -> chain.filter(exchange)));
    }

    private static void stamp(final Object handler, final ServerWebExchange exchange) {

        if (!(handler instanceof final HandlerMethod handlerMethod)) {

            return;
        }
        final DeprecatedApi marker = markerOf(handlerMethod);

        if (marker == null) {

            return;
        }
        final HttpHeaders headers = exchange.getResponse().getHeaders();
        final LocalDate since = parse(marker.deprecatedSince());
        final LocalDate sunset = parse(marker.sunsetAt());

        if (since != null) {

            headers.set(DEPRECATION_HEADER, "@" + since.atStartOfDay(ZoneOffset.UTC).toEpochSecond());
        }

        if (sunset != null) {

            headers.set(SUNSET_HEADER, IMF_FIXDATE.format(sunset.atStartOfDay(ZoneOffset.UTC)));
        }

        if (!marker.replacedBy().isEmpty()) {

            headers.add(LINK_HEADER, "<" + marker.replacedBy() + ">; rel=\"successor-version\"");
        }
    }

    private static @Nullable DeprecatedApi markerOf(final HandlerMethod handlerMethod) {

        final DeprecatedApi onMethod = handlerMethod.getMethodAnnotation(DeprecatedApi.class);

        if (onMethod != null) {

            return onMethod;
        }
        return handlerMethod.getBeanType().getAnnotation(DeprecatedApi.class);
    }

    private static @Nullable LocalDate parse(final String isoDate) {

        if (isoDate.isEmpty()) {

            return null;
        }

        try {

            return LocalDate.parse(isoDate);
        } catch (final DateTimeParseException ignored) {

            // Advisory header: a malformed annotation value is dropped, never turned into a failed request.
            return null;
        }
    }
}
