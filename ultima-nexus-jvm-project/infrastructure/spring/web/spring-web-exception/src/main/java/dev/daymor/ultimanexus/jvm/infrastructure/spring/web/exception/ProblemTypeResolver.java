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
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ProblemType;

/**
 * Builds the RFC 9457 {@code type} URI for a problem response.
 *
 * <p>
 * Resolution combines the runtime-configured
 * {@link ErrorResponseProperties#baseUri()} with a per-problem slug
 * resolved from either a {@link ProblemType} annotation on a
 * carrier class or an explicit slug string. When either input is
 * missing — no base URI, no annotation/slug — the resolver returns
 * {@code null}, which the caller treats as "omit the {@code type}
 * member entirely" (RFC 9457's {@code about:blank} default).
 * </p>
 *
 * <p>
 * Slug concatenation tolerates a trailing {@code /} on the base URI
 * and a leading {@code /} on the slug — at most one separator is
 * inserted regardless of how either was configured.
 * </p>
 *
 * {@snippet :
 *
 * ProblemTypeResolver resolver
 *     = new ProblemTypeResolver(new ErrorResponseProperties("https://docs.example.com/errors/"));
 *
 * // From an annotation on a request DTO:
 * URI uri = resolver.resolve(WidgetCreateRequest.class);
 *
 * // Or from an explicit slug:
 * URI uri2 = resolver.resolve("widget-validation");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ProblemTypeResolver {

    /** The runtime configuration. */
    private final ErrorResponseProperties properties;

    /**
     * Creates a resolver bound to the given properties.
     *
     * @param properties the runtime configuration; must not be
     *                   {@code null}. Pass
     *                   {@link ErrorResponseProperties#DEFAULTS} to
     *                   disable {@code type} emission outright.
     */
    public ProblemTypeResolver(final ErrorResponseProperties properties) {

        this.properties = Objects.requireNonNull(properties, "properties");
    }

    /**
     * Resolves the {@code type} URI for the {@link ProblemType}
     * annotation on the given class, or {@code null} when the
     * annotation is absent or no base URI is configured.
     *
     * @param  carrier the class that may carry a
     *                 {@link ProblemType} annotation, or
     *                 {@code null}.
     * @return         the absolute {@code type} URI, or {@code null}
     *                 to indicate "omit the type member".
     */
    @Nullable
    public URI resolve(@Nullable final Class<?> carrier) {

        if (carrier == null) {

            return null;
        }
        final ProblemType annotation = carrier.getAnnotation(ProblemType.class);

        if (annotation == null) {

            return null;
        }
        return resolve(annotation.value());
    }

    /**
     * Resolves the {@code type} URI for the given slug, or
     * {@code null} when the slug is blank or no base URI is
     * configured.
     *
     * @param  slug the URI slug to append to the base URI, or
     *              {@code null}.
     * @return      the absolute {@code type} URI, or {@code null}
     *              to indicate "omit the type member".
     */
    @Nullable
    public URI resolve(@Nullable final String slug) {

        if (slug == null || slug.isBlank() || !properties.hasBaseUri()) {

            return null;
        }
        final String base = Objects.requireNonNull(properties.baseUri());
        final String normalisedBase;

        if (base.endsWith("/")) {

            normalisedBase = base.substring(0, base.length() - 1);
        } else {

            normalisedBase = base;
        }
        final String normalisedSlug;

        if (slug.startsWith("/")) {

            normalisedSlug = slug.substring(1);
        } else {

            normalisedSlug = slug;
        }
        return URI.create(normalisedBase + "/" + normalisedSlug);
    }
}
