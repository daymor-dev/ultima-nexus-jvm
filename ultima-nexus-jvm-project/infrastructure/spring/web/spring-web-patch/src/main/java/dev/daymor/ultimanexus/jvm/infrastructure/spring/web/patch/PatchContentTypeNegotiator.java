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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch;

import java.util.Objects;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.application.exception.UnsupportedPatchStrategyException;

/**
 * Resolves an inbound HTTP {@code Content-Type} to the
 * corresponding {@link PatchStrategy} and enforces the per-resource
 * allow-list.
 *
 * <p>
 * Mapping table:
 * </p>
 * <ul>
 * <li>{@code application/json} → {@link PatchStrategy#MERGE_DTO}.</li>
 * <li>{@code application/merge-patch+json} →
 * {@link PatchStrategy#MERGE_PATCH}.</li>
 * <li>{@code application/json-patch+json} →
 * {@link PatchStrategy#JSON_PATCH}.</li>
 * <li>Missing {@code Content-Type} header — falls back to the
 * configured default strategy from {@link PatchProperties}.</li>
 * </ul>
 *
 * <p>
 * Once a {@link PatchStrategy} is resolved, the negotiator checks
 * the per-resource allow-list (typically declared via
 * {@code @Patch(allowed = ...)} on the source record). A
 * mismatch raises {@link UnsupportedPatchStrategyException},
 * which the adapter layer translates into HTTP 415 Unsupported
 * Media Type.
 * </p>
 *
 * {@snippet :
 *
 * PatchContentTypeNegotiator negotiator = new PatchContentTypeNegotiator(PatchProperties.defaults());
 *
 * PatchStrategy resolved = negotiator.negotiate("application/merge-patch+json",
 *     EnumSet.of(PatchStrategy.MERGE_DTO, PatchStrategy.MERGE_PATCH));
 *
 * // resolved == PatchStrategy.MERGE_PATCH
 * }
 *
 * @author Malcolm Rozé
 * @see    PatchStrategy
 * @see    PatchProperties
 * @since  0.9.0
 */
public final class PatchContentTypeNegotiator {

    /** Media type for the RFC 7396 JSON Merge Patch wire format. */
    public static final MediaType APPLICATION_MERGE_PATCH_JSON = MediaType.valueOf("application/merge-patch+json");

    /** Media type for the RFC 6902 JSON Patch wire format. */
    public static final MediaType APPLICATION_JSON_PATCH_JSON = MediaType.valueOf("application/json-patch+json");

    /** Runtime configuration carrying the default strategy used when {@code Content-Type} is absent. */
    private final PatchProperties properties;

    /**
     * Creates a negotiator backed by the given properties.
     *
     * @param properties Runtime configuration carrying the default
     *                   strategy used when {@code Content-Type} is
     *                   absent.
     */
    public PatchContentTypeNegotiator(final PatchProperties properties) {

        this.properties = Objects.requireNonNull(properties, "properties");
    }

    /**
     * Resolves the {@code Content-Type} header to a
     * {@link PatchStrategy} and validates it against the per-resource
     * allow-list.
     *
     * @param  contentTypeHeader                 The raw
     *                                           {@code Content-Type}
     *                                           header value, or
     *                                           {@code null} when the
     *                                           request omitted it.
     * @param  allowed                           Per-resource allow-list
     *                                           (typically derived from
     *                                           {@code @Patch(allowed = ...)}).
     *                                           Must be non-empty.
     * @return                                   The resolved
     *                                           {@link PatchStrategy}.
     * @throws UnsupportedPatchStrategyException When the resolved
     *                                           strategy is not in the
     *                                           allow-list.
     */
    public PatchStrategy negotiate(@Nullable final String contentTypeHeader, final Set<PatchStrategy> allowed) {

        Objects.requireNonNull(allowed, "allowed");

        if (allowed.isEmpty()) {

            throw new IllegalArgumentException("allowed must contain at least one PatchStrategy");
        }

        final PatchStrategy resolved = resolveStrategy(contentTypeHeader);

        if (!allowed.contains(resolved)) {

            throw new UnsupportedPatchStrategyException("Resource accepts "
                + describe(allowed)
                + "; got "
                + describe(Set.of(resolved))
                + " (Content-Type: "
                + describeHeader(contentTypeHeader)
                + ")");
        }

        return resolved;
    }

    private PatchStrategy resolveStrategy(@Nullable final String contentTypeHeader) {

        if (contentTypeHeader == null || contentTypeHeader.isBlank()) {

            return properties.defaultStrategy();
        }

        final MediaType mediaType = parseMediaType(contentTypeHeader);
        final PatchStrategy mapped = mapMediaType(mediaType);

        if (mapped == null) {

            throw new UnsupportedPatchStrategyException(
                "Content-Type '" + contentTypeHeader + "' does not map to any known PATCH strategy");
        }

        return mapped;
    }

    private static MediaType parseMediaType(final String contentTypeHeader) {

        try {

            return MediaType.parseMediaType(contentTypeHeader);
        } catch (final InvalidMediaTypeException cause) {

            throw new UnsupportedPatchStrategyException("Malformed Content-Type header: " + contentTypeHeader, cause);
        }
    }

    @Nullable
    private static PatchStrategy mapMediaType(final MediaType mediaType) {

        final PatchStrategy mapped;

        if (APPLICATION_JSON_PATCH_JSON.isCompatibleWith(mediaType)) {

            mapped = PatchStrategy.JSON_PATCH;
        } else if (APPLICATION_MERGE_PATCH_JSON.isCompatibleWith(mediaType)) {

            mapped = PatchStrategy.MERGE_PATCH;
        } else if (MediaType.APPLICATION_JSON.isCompatibleWith(mediaType)) {

            mapped = PatchStrategy.MERGE_DTO;
        } else {

            mapped = null;
        }

        return mapped;
    }

    private static String describeHeader(@Nullable final String contentTypeHeader) {

        if (contentTypeHeader == null) {

            return "<absent>";
        }

        return contentTypeHeader;
    }

    private static String describe(final Set<PatchStrategy> strategies) {

        final StringBuilder builder = new StringBuilder();
        boolean first = true;

        for (final PatchStrategy strategy: strategies) {

            if (!first) {

                builder.append(", ");
            }
            builder.append(mediaTypeFor(strategy));
            first = false;
        }

        return builder.toString();
    }

    private static String mediaTypeFor(final PatchStrategy strategy) {

        return switch (strategy) {

            case MERGE_DTO -> MediaType.APPLICATION_JSON_VALUE;
            case MERGE_PATCH -> APPLICATION_MERGE_PATCH_JSON.toString();
            case JSON_PATCH -> APPLICATION_JSON_PATCH_JSON.toString();
        };
    }
}
