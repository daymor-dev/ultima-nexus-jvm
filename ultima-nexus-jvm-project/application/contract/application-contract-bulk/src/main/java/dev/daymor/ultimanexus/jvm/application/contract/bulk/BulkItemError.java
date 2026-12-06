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

package dev.daymor.ultimanexus.jvm.application.contract.bulk;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * A framework-agnostic, RFC-7807-shaped error carried by a
 * failed {@link BulkItemOutcome}.
 *
 * <p>
 * The four components mirror the
 * <a href="https://www.rfc-editor.org/rfc/rfc9457">RFC 9457</a>
 * (formerly RFC 7807) {@code application/problem+json} members so
 * a web-layer adapter can serialize a {@code BulkItemError}
 * straight into a problem document — but the record imports
 * nothing from Spring or any web framework, keeping this contract
 * package persistence- and transport-agnostic. The application
 * service builds one per failed item from whatever exception the
 * per-item write raised; the {@code BulkResponseEncoder} in the
 * web layer maps it onto the runtime's problem-detail type.
 * </p>
 *
 * {@snippet :
 *
 * BulkItemError error = BulkItemError.of("https://ultima-nexus.dev/problems/validation", "Validation failed", 400,
 *     "name must not be blank");
 *
 * BulkItemError minimal = BulkItemError.of(409, "Optimistic-lock conflict");
 * }
 *
 * @param  type   the problem-type URI (a stable identifier for
 *                the error category); may be {@code null} when no
 *                dedicated type URI exists, in which case the
 *                adapter substitutes {@code "about:blank"}.
 * @param  title  a short, human-readable summary of the problem
 *                type; never {@code null}.
 * @param  status the HTTP status code that best describes the
 *                failure of this item (e.g. {@code 400},
 *                {@code 409}, {@code 422}); must be in the
 *                {@code 400..599} range.
 * @param  detail a human-readable explanation specific to this
 *                occurrence; may be {@code null} when the
 *                {@code title} is self-explanatory.
 * @author        Malcolm Rozé
 * @see           BulkItemOutcome
 * @since         0.9.0
 */
public record BulkItemError(@Nullable String type, String title, int status, @Nullable String detail) {

    /** Lowest valid HTTP status code an item error may carry. */
    private static final int MIN_ERROR_STATUS = 400;

    /** Highest valid HTTP status code an item error may carry. */
    private static final int MAX_ERROR_STATUS = 599;

    /**
     * Canonical constructor validating {@code title} and
     * {@code status}.
     *
     * @throws NullPointerException     when {@code title} is
     *                                  {@code null}.
     * @throws IllegalArgumentException when {@code status} is
     *                                  outside {@code 400..599}.
     */
    public BulkItemError {

        Objects.requireNonNull(title, "title");

        if (status < MIN_ERROR_STATUS || status > MAX_ERROR_STATUS) {

            throw new IllegalArgumentException("status must be a 4xx or 5xx HTTP status code, but was " + status);
        }
    }

    /**
     * Creates a fully-specified item error.
     *
     * @param  type   the problem-type URI, or {@code null}.
     * @param  title  the short human-readable summary.
     * @param  status the 4xx/5xx HTTP status code.
     * @param  detail the occurrence-specific explanation, or
     *                {@code null}.
     * @return        a new {@code BulkItemError}.
     */
    public static BulkItemError of(
        @Nullable final String type, final String title, final int status, @Nullable final String detail) {

        return new BulkItemError(type, title, status, detail);
    }

    /**
     * Creates a minimal item error carrying only a status and a
     * title (no type URI, no detail).
     *
     * @param  status the 4xx/5xx HTTP status code.
     * @param  title  the short human-readable summary.
     * @return        a new {@code BulkItemError}.
     */
    public static BulkItemError of(final int status, final String title) {

        return new BulkItemError(null, title, status, null);
    }
}
