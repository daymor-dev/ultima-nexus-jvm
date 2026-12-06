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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.adapter;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

/**
 * Evaluates the write-side preconditions of one request in the order RFC 9110 prescribes, for every write surface.
 *
 * <p>
 * RFC 9110 section 13.1.4 says a recipient MUST ignore {@code If-Unmodified-Since} if the request contains
 * {@code If-Match}, because the entity-tag is the stronger validator; section 13.2.2 orders the evaluation the same
 * way: {@code If-Match} first, then {@code If-Unmodified-Since} only when {@code If-Match} is absent (checked
 * 2026-10-30 against RFC 9110, sections 13.1.1, 13.1.4 and 13.2.2). The blocking controllers, the reactive PUT, PATCH
 * and DELETE, and their generated hooks all decide through this one class, so no surface can disagree about it.
 * </p>
 *
 * <p>
 * Each header is judged by {@link ConditionalRequestSupport#ifMatchPasses} and
 * {@link ConditionalRequestSupport#ifUnmodifiedSincePasses}. A malformed header that is evaluated fails closed: RFC
 * 9110
 * section 13.1.4 would have an invalid date ignored, which the framework refuses to do for a write, so a typo never
 * silently overwrites or deletes. A malformed date next to an {@code If-Match} is ignored, as every date is.
 * </p>
 *
 * {@snippet :
 *
 * boolean pass = WritePreconditions.passes("\"3\"", 3L, "Sat, 09 May 2026 12:00:00 GMT", modified);
 * // true: the tag matches, and the date is not looked at
 * }
 *
 * @author Malcolm Rozé
 * @see    ConditionalRequestSupport
 * @since  0.9.0
 */
public final class WritePreconditions {

    private WritePreconditions() {

        // Not instantiable
    }

    /**
     * Returns the {@code If-Unmodified-Since} header a write must evaluate, which is none when the request also
     * carries {@code If-Match}.
     *
     * @param  ifMatchHeader           the raw {@code If-Match} header value, or {@code null} when absent.
     * @param  ifUnmodifiedSinceHeader the raw {@code If-Unmodified-Since} header value, or {@code null} when absent.
     * @return                         {@code null} when {@code If-Match} is present, else
     *                                 {@code ifUnmodifiedSinceHeader}.
     */
    @Nullable
    public static String ifUnmodifiedSinceFor(
        @Nullable final String ifMatchHeader, @Nullable final String ifUnmodifiedSinceHeader) {

        if (ifMatchHeader != null && !ifMatchHeader.isBlank()) {

            return null;
        }

        return ifUnmodifiedSinceHeader;
    }

    /**
     * Evaluates the write-side preconditions in the order of RFC 9110 section 13.2.2: {@code If-Match} decides when it
     * is present, and {@code If-Unmodified-Since} only when it is not. Absent headers pass.
     *
     * @param  ifMatchHeader           the raw {@code If-Match} header value, or {@code null} when absent.
     * @param  currentVersion          the server-side optimistic-lock version, or {@code null} when unversioned.
     * @param  ifUnmodifiedSinceHeader the raw {@code If-Unmodified-Since} header value, or {@code null} when absent.
     * @param  currentLastModifiedAt   the server-side last-modified instant, or {@code null} when unknown.
     * @return                         {@code true} when the write may proceed; {@code false} when it answers 412.
     */
    public static boolean passes(
        @Nullable final String ifMatchHeader, @Nullable final Long currentVersion,
        @Nullable final String ifUnmodifiedSinceHeader, @Nullable final Instant currentLastModifiedAt) {

        return ConditionalRequestSupport.ifMatchPasses(ifMatchHeader, currentVersion)
            && ConditionalRequestSupport.ifUnmodifiedSincePasses(
                ifUnmodifiedSinceFor(ifMatchHeader, ifUnmodifiedSinceHeader), currentLastModifiedAt);
    }
}
