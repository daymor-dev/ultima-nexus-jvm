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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.deprecation;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.jspecify.annotations.Nullable;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Spring MVC {@link HandlerInterceptor} that emits the RFC 9745
 * {@code Deprecation}, RFC 8594 {@code Sunset}, and RFC 8288
 * {@code Link; rel="successor-version"} response headers on every
 * request handled by a method or controller carrying
 * {@link DeprecatedApi}.
 *
 * <p>
 * <b>Resolution order</b>. The interceptor reads the
 * {@code @DeprecatedApi} declared directly on the
 * {@link HandlerMethod#getMethod() handler method} first; when
 * absent, it falls back to the annotation on
 * {@link HandlerMethod#getBeanType() the controller class}. A
 * method-level annotation always wins for that one request — a
 * deliberately empty {@code @DeprecatedApi()} on the method opts
 * the method out of any class-level deprecation headers.
 * </p>
 *
 * <p>
 * Formats:
 * </p>
 * <ul>
 * <li>{@code Deprecation} — RFC 9651 sf-date ({@code @<unix-time>}).
 * The unix-time is computed from {@link DeprecatedApi#deprecatedSince()}
 * (ISO-8601 local date, midnight UTC); when the annotation value is
 * empty, the value is omitted.</li>
 * <li>{@code Sunset} — IMF-fixdate
 * ({@code EEE, dd MMM yyyy HH:mm:ss GMT}). The date is computed
 * from {@link DeprecatedApi#sunsetAt()} (ISO-8601 local date,
 * midnight UTC); when the annotation value is empty, the header is
 * omitted.</li>
 * <li>{@code Link} — RFC 8288
 * {@code <{replacedBy}>; rel="successor-version"}; emitted only
 * when {@link DeprecatedApi#replacedBy()} is non-empty.</li>
 * </ul>
 *
 * <p>
 * Malformed annotation values are logged-and-ignored: the rest of
 * the request still completes normally — a deprecation header is
 * advisory and must not break the response.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    DeprecatedApi
 * @since  0.9.0
 */
public final class DeprecationHeaderInterceptor implements HandlerInterceptor {

    /** RFC 9745 response header name. */
    public static final String DEPRECATION_HEADER = "Deprecation";

    /** RFC 8594 response header name. */
    public static final String SUNSET_HEADER = "Sunset";

    /** RFC 8288 response header name. */
    public static final String LINK_HEADER = "Link";

    /** IMF-fixdate format ({@code EEE, dd MMM yyyy HH:mm:ss GMT}) shared by HTTP date headers. */
    private static final DateTimeFormatter IMF_FIXDATE
        = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.ROOT);

    @Override
    public
        boolean preHandle(final HttpServletRequest request, final HttpServletResponse response, final Object handler) {

        if (!(handler instanceof final HandlerMethod handlerMethod)) {

            return true;
        }
        final DeprecatedApi annotation = resolveAnnotation(handlerMethod);

        if (annotation == null) {

            return true;
        }
        emitDeprecation(response, annotation.deprecatedSince());
        emitSunset(response, annotation.sunsetAt());
        emitLink(response, annotation.replacedBy());
        return true;
    }

    private static @Nullable DeprecatedApi resolveAnnotation(final HandlerMethod handlerMethod) {

        final DeprecatedApi methodLevel = handlerMethod.getMethodAnnotation(DeprecatedApi.class);

        if (methodLevel != null) {

            return methodLevel;
        }
        return handlerMethod.getBeanType().getAnnotation(DeprecatedApi.class);
    }

    private static void emitDeprecation(final HttpServletResponse response, final String deprecatedSince) {

        if (deprecatedSince.isEmpty()) {

            return;
        }
        final LocalDate parsed = parseIsoDate(deprecatedSince);

        if (parsed == null) {

            return;
        }
        final long epochSeconds = parsed.atStartOfDay(ZoneOffset.UTC).toEpochSecond();
        response.setHeader(DEPRECATION_HEADER, "@" + epochSeconds);
    }

    private static void emitSunset(final HttpServletResponse response, final String sunsetAt) {

        if (sunsetAt.isEmpty()) {

            return;
        }
        final LocalDate parsed = parseIsoDate(sunsetAt);

        if (parsed == null) {

            return;
        }
        response.setHeader(SUNSET_HEADER, IMF_FIXDATE.format(parsed.atStartOfDay(ZoneOffset.UTC)));
    }

    private static void emitLink(final HttpServletResponse response, final String replacedBy) {

        if (replacedBy.isEmpty()) {

            return;
        }
        response.addHeader(LINK_HEADER, "<" + replacedBy + ">; rel=\"successor-version\"");
    }

    private static @Nullable LocalDate parseIsoDate(final String isoDate) {

        try {

            return LocalDate.parse(isoDate);
        } catch (final DateTimeParseException ignored) {

            // Malformed annotation value — advisory header, drop silently.
            return null;
        }
    }
}
