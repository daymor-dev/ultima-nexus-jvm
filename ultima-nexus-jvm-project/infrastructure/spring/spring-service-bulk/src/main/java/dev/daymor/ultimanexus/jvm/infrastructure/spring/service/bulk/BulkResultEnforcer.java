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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemError;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * Enforces the {@code Prefer: handling=strict} contract on a
 * completed body-driven {@link BulkResult}.
 *
 * <p>
 * A strict request runs under {@link dev.daymor.ultimanexus.jvm.annotation.BulkStrategy#ALL_OR_NOTHING}
 * (see {@link BulkStrategyResolver}), so when any item fails the
 * transaction has already rolled back and nothing was persisted —
 * but the resolved {@code BulkResult} still reports the failure
 * (one {@code FAILED} outcome, the rest {@code SKIPPED}). Surfacing
 * that as the usual {@code 207 Multi-Status} would be misleading
 * for a caller that asked for all-or-nothing semantics; instead
 * this helper rethrows it as an {@link InvalidInputException}
 * (HTTP 400) carrying the first failure's detail, so the caller
 * gets a single clear "the request was rejected" signal. A
 * lenient (or unspecified-handling) request is returned unchanged.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    BulkStrategyResolver
 * @since  0.9.0
 */
public final class BulkResultEnforcer {

    /** Not instantiable — static helper only. */
    private BulkResultEnforcer() {

        // Not instantiable
    }

    /**
     * Returns {@code result} unchanged unless {@code request.strict()}
     * and {@code result} reports a failure, in which case an
     * {@link InvalidInputException} is thrown.
     *
     * @param  <T>                   the item type carried by the
     *                               result outcomes.
     * @param  request               the parsed bulk request; never
     *                               {@code null}.
     * @param  result                the completed bulk result;
     *                               never {@code null}.
     * @return                       {@code result} when the request
     *                               is lenient or every item
     *                               succeeded.
     * @throws InvalidInputException when the request is strict and
     *                               at least one item failed.
     */
    public static <T> BulkResult<T> enforceStrictHandling(final BulkRequest<?> request, final BulkResult<T> result) {

        if (!request.strict() || result.allSucceeded()) {

            return result;
        }
        throw new InvalidInputException("Prefer: handling=strict — at least one item failed, so the whole request was"
            + " rejected without committing any change"
            + firstFailureSuffix(result));
    }

    private static String firstFailureSuffix(final BulkResult<?> result) {

        for (final BulkItemOutcome<?> outcome: result.outcomes()) {

            final BulkItemError error = outcome.error();

            if (error != null && error.detail() != null) {

                return " (first failure at item " + outcome.index() + ": " + error.detail() + ')';
            }
        }
        return "";
    }
}
