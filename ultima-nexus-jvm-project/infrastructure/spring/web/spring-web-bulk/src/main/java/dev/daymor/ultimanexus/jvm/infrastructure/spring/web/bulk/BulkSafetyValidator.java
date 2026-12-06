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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk;

import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.exception.BulkSafetyViolationException;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * Enforces the request-level safety guards before a bulk or
 * filtered-write controller hands off to the adapter layer:
 * whether an unfiltered (whole-collection) write is permitted,
 * whether an {@code Idempotency-Key} header is mandatory, the
 * {@code ?limit}-requires-{@code ?order} rule, and the per-request
 * {@code Prefer: max-affected} clamp.
 *
 * <p>
 * Each guard reads the resolved {@link BulkLimits} (already the
 * product of the per-entity {@code @Bulk}, the
 * {@code ultima-nexus.bulk.*} properties, and any per-request
 * {@code Prefer:} override). The unfiltered-write and
 * idempotency-key guards at policy {@link BulkSafety#ENFORCE} fail
 * the request with {@link BulkSafetyViolationException} — the
 * payload is well-formed, the server declines to act on it, so the
 * framework's exception handler renders it as HTTP 422
 * {@code application/problem+json}; at {@link BulkSafety#WARN} they
 * log and continue; at {@link BulkSafety#OFF} (or
 * {@link BulkSafety#INHERIT}, which never reaches a resolved
 * policy) they are silent. The {@code ?limit}-requires-{@code ?order}
 * guard, by contrast, rejects a malformed request with
 * {@link InvalidInputException} (HTTP 400).
 * </p>
 *
 * {@snippet :
 *
 * BulkSafetyValidator validator = new BulkSafetyValidator();
 *
 * // Unfiltered DELETE under ENFORCE without ?confirmEmpty=true → throws
 * validator.requireUnfilteredWriteAllowed(BulkOperation.DELETE_ALL, limits, null);
 *
 * // ?limit=100 without ?order → throws
 * validator.requireOrderWhenLimited(prefs);
 * }
 *
 * @author Malcolm Rozé
 * @see    BulkLimits
 * @since  0.9.0
 */
public final class BulkSafetyValidator {

    /** Logger for {@link BulkSafety#WARN}-level guard hits. */
    private static final Logger LOGGER = System.getLogger(BulkSafetyValidator.class.getName());

    /** Constructor-argument / require-non-null label for the resolved limits. */
    private static final String LIMITS = "limits";

    /** Constructor-argument / require-non-null label for the resolved preferences. */
    private static final String PREFERENCES = "preferences";

    /** Query-parameter value treated as boolean {@code true}. */
    private static final String TRUE_TOKEN = "true";

    /**
     * Checks that a write whose request carried no predicate — a
     * {@code DELETE_ALL}, {@code UPDATE_ALL}, or a {@code *_FILTERED}
     * verb invoked without a filter — is permitted under the
     * resolved filter-required policy for {@code operation}. When the
     * request DID carry a non-empty filter ({@code filter} non-null
     * and not {@link FilterRequest#isEmpty() empty}) the check is a
     * no-op; otherwise the {@code ?confirmEmpty=true} query
     * parameter is the escape hatch. A body-driven operation — one
     * that is not {@link BulkOperation#isPredicateScoped() predicate
     * scoped} — writes only the items it was sent and is never
     * subject to the check.
     *
     * @param  operation                    the bulk operation being
     *                                      attempted; never {@code null}.
     * @param  limits                       the resolved limits; never
     *                                      {@code null}.
     * @param  confirmEmptyParam            the {@code ?confirmEmpty} query
     *                                      parameter value, or {@code null};
     *                                      {@code "true"} (case-insensitive)
     *                                      authorises the write.
     * @param  filter                       the resolved request filter, or
     *                                      {@code null} for a body-driven
     *                                      operation that carries no filter;
     *                                      a non-empty filter makes the
     *                                      guard a no-op.
     * @throws BulkSafetyViolationException when the policy is
     *                                      {@link BulkSafety#ENFORCE} and
     *                                      the request neither carried a
     *                                      filter nor confirmed.
     */
    public void requireUnfilteredWriteAllowed(
        final BulkOperation operation, final BulkLimits limits, @Nullable final String confirmEmptyParam,
        @Nullable final FilterRequest filter) {

        Objects.requireNonNull(operation, "operation");
        Objects.requireNonNull(limits, LIMITS);

        if (!operation.isPredicateScoped() || filter != null && !filter.isEmpty() || isTrueToken(confirmEmptyParam)) {

            return;
        }
        final String detail = operation
            + " over an unfiltered collection is a whole-collection write; add a filter predicate or "
            + "?confirmEmpty=true to authorise it";
        enforce(limits.filterRequiredPolicyFor(operation), detail);
    }

    /**
     * Checks that an {@code Idempotency-Key} header is present when
     * the resolved policy requires one.
     *
     * @param  limits                       the resolved limits; never
     *                                      {@code null}.
     * @param  idempotencyKey               the {@code Idempotency-Key}
     *                                      request header value, or
     *                                      {@code null} / blank when the
     *                                      request omitted it.
     * @throws BulkSafetyViolationException when the policy is
     *                                      {@link BulkSafety#ENFORCE} and
     *                                      no key was supplied.
     */
    public void requireIdempotencyKey(final BulkLimits limits, @Nullable final String idempotencyKey) {

        Objects.requireNonNull(limits, LIMITS);

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {

            return;
        }
        enforce(limits.idempotencyRequiredPolicy(), "this operation requires an Idempotency-Key request header");
    }

    /**
     * Checks the {@code ?limit}-requires-{@code ?order} rule: a
     * bounded filtered write must name a (unique) ordering column
     * so the bound is deterministic.
     *
     * @param  preferences           the resolved per-request
     *                               preferences; never {@code null}.
     * @throws InvalidInputException when {@code ?limit} is present
     *                               and {@code ?order} is not.
     */
    public void requireOrderWhenLimited(final BulkPreferences preferences) {

        Objects.requireNonNull(preferences, PREFERENCES);

        if (preferences.limit() != null && preferences.order() == null) {

            throw new InvalidInputException(
                "?limit=" + preferences.limit() + " requires ?order=<column> so the bounded write is deterministic");
        }
    }

    /**
     * Resolves the effective affected-row cap for the request:
     * the configured {@link BulkLimits#maxAffectedRows()} unless
     * the request sent a strictly-smaller {@code Prefer:
     * max-affected=N}, in which case the smaller value wins (the
     * directive can only narrow, never widen, the configured cap).
     *
     * @param  limits      the resolved limits; never {@code null}.
     * @param  preferences the resolved per-request preferences;
     *                     never {@code null}.
     * @return             the effective affected-row cap.
     */
    public int resolveAffectedRowCap(final BulkLimits limits, final BulkPreferences preferences) {

        Objects.requireNonNull(limits, LIMITS);
        Objects.requireNonNull(preferences, PREFERENCES);
        final Integer requested = preferences.maxAffectedOverride();

        if (requested == null) {

            return limits.maxAffectedRows();
        }
        return Math.min(limits.maxAffectedRows(), requested);
    }

    private static void enforce(final BulkSafety policy, final String detail) {

        switch (policy) {

            case ENFORCE -> throw new BulkSafetyViolationException(detail);
            case WARN -> LOGGER.log(Level.WARNING, "Bulk safety guard (WARN): {0}", detail);
            default -> {

                // OFF / INHERIT: no guard active at this policy level
            }
        }
    }

    private static boolean isTrueToken(@Nullable final String value) {

        return value != null && TRUE_TOKEN.equalsIgnoreCase(value.trim());
    }
}
