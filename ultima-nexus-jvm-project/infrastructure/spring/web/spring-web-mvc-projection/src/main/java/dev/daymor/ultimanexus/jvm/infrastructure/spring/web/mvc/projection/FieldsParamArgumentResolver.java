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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.projection;

import java.util.ArrayList;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;

import org.jspecify.annotations.Nullable;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * {@link HandlerMethodArgumentResolver} that binds the inbound
 * {@code ?fields=} query parameter into a {@link FieldsParam}
 * for controller methods declared with a {@link FieldsParam}
 * parameter.
 *
 * <p>
 * Supported parameter shapes:
 * </p>
 * <ul>
 * <li>Repeated form: {@code ?fields=id&fields=name} —
 * one value per occurrence;</li>
 * <li>Comma-separated form: {@code ?fields=id,name} — split
 * on {@code ,} per the Google APIs / 2026 REST idiom;</li>
 * <li>Either form may use the camelCase
 * ({@code companyHeadquartersName}) or dotted
 * ({@code company.headquarters.name}) spelling — both resolve
 * to the same projection leaf via
 * {@code ProjectionLeafRegistry.find}.</li>
 * </ul>
 *
 * <p>
 * Whitespace around each name is trimmed; empty entries (e.g.
 * {@code ?fields=id,,name}) are dropped silently. Fields are
 * preserved in request order so the response columns match.
 * </p>
 *
 * <p>
 * <b>Conflict with {@code ?expand=}:</b> when {@code ?fields=}
 * is non-empty and {@code ?expand=} is also present, the
 * resolver throws {@link InvalidInputException} (mapped to
 * HTTP 400 by the adapter layer). Rationale: when
 * {@code ?fields=} is present, the projection <i>is</i> the
 * fetch plan — a relationship-prefixed field name like
 * {@code company.headquarters.name} implies the
 * {@code LEFT JOIN}s the projection needs, and any extra
 * {@code ?expand=} would silently load entity relationships
 * the response does not return. Failing fast surfaces the
 * conflict to the caller.
 * </p>
 *
 * <p>
 * The resolver itself does not validate field names against any
 * particular {@code ProjectionLeafRegistry} — the controller
 * (or its on-the-fly resolver bean) does that, so a typo
 * surfaces with the per-entity diagnostic
 * ({@code "unknown projection field 'foo'; available: …"})
 * that lists the entity's actual catalogue.
 * </p>
 *
 * <p>
 * Registered by the {@code configuration-spring-projection}
 * auto-configuration module.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FieldsParam
 * @since  0.9.0
 */
public final class FieldsParamArgumentResolver implements HandlerMethodArgumentResolver {

    /** Name of the field-selection query parameter. */
    private static final String FIELDS_PARAM = "fields";

    /** Name of the eager-fetch query parameter (re-declared here to avoid coupling to spring-web-pagination). */
    private static final String EXPAND_PARAM = "expand";

    /** Comma separator used to split combined {@code ?fields=a,b} values. */
    private static final String COMMA = ",";

    @Override
    public boolean supportsParameter(final MethodParameter parameter) {

        return FieldsParam.class.equals(parameter.getParameterType());
    }

    @Override
    public @Nullable Object resolveArgument(
        final MethodParameter parameter, final @Nullable ModelAndViewContainer mavContainer,
        final NativeWebRequest webRequest, final @Nullable WebDataBinderFactory binderFactory) {

        final HttpServletRequest servletRequest = webRequest.getNativeRequest(HttpServletRequest.class);

        if (servletRequest == null) {

            return FieldsParam.empty();
        }
        final String[] raw = servletRequest.getParameterValues(FIELDS_PARAM);

        if (raw == null || raw.length == 0) {

            return FieldsParam.empty();
        }
        final List<String> parsed = parseFields(raw);
        rejectExpandConflict(servletRequest, parsed);
        return new FieldsParam(parsed, true);
    }

    private static List<String> parseFields(final String... raw) {

        final List<String> parsed = new ArrayList<>(raw.length);

        for (final String value: raw) {

            if (value == null || value.isBlank()) {

                continue;
            }

            for (final String token: value.split(COMMA)) {

                final String trimmed = token.trim();

                if (!trimmed.isBlank()) {

                    parsed.add(trimmed);
                }
            }
        }
        return parsed;
    }

    private static void rejectExpandConflict(final HttpServletRequest servletRequest, final List<String> parsed) {

        if (parsed.isEmpty()) {

            return;
        }
        final String[] expand = servletRequest.getParameterValues(EXPAND_PARAM);

        if (expand == null) {

            return;
        }

        for (final String value: expand) {

            if (value != null && !value.isBlank()) {

                throw new InvalidInputException(
                    "?fields= and ?expand= cannot be combined: ?fields= already implies the joins the projection"
                        + " needs. Drop ?expand= or move the relationship name into the ?fields= list.");
            }
        }
    }
}
