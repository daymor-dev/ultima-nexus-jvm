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

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * Phase-one checks a body-driven bulk service runs against the
 * resolved {@link BulkLimits} before opening any transaction.
 *
 * <p>
 * Currently the service-level guard is the request-size cap
 * ({@link BulkLimits#maxItems()}); the filter-required and
 * idempotency-key protections are enforced earlier, in the web
 * layer, against the parsed request and headers — by the time a
 * request reaches the service it carries an already-resolved
 * {@link BulkLimits} and a strategy. An oversized request is a
 * client error and surfaces as an {@link InvalidInputException}
 * (HTTP 400) without touching the persistence layer.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    BulkLimits
 * @since  0.9.0
 */
public final class BulkRequestPreconditions {

    /** Not instantiable — static helper only. */
    private BulkRequestPreconditions() {

        // Not instantiable
    }

    /**
     * Rejects a body-driven bulk request whose item count exceeds
     * {@link BulkLimits#maxItems()}.
     *
     * @param  itemCount             the number of items (or
     *                               identifiers) the request
     *                               carries; non-negative.
     * @param  limits                the resolved per-request
     *                               caps; never {@code null}.
     * @throws InvalidInputException when {@code itemCount}
     *                               exceeds {@link BulkLimits#maxItems()}.
     */
    public static void requireWithinItemCap(final int itemCount, final BulkLimits limits) {

        if (itemCount > limits.maxItems()) {

            throw new InvalidInputException("Bulk request carries "
                + itemCount
                + " items, which exceeds the configured maximum of "
                + limits.maxItems()
                + " — split the request into smaller batches");
        }
    }

    /**
     * Rejects a bulk patch whose target identifiers are not parallel to its
     * patch documents.
     *
     * {@snippet :
     *
     * BulkRequestPreconditions.requireParallelTargets(request.items().size(), targetIds.size());
     * }
     *
     * @param  documentCount         the number of patch documents.
     * @param  targetCount           the number of target identifiers.
     * @throws InvalidInputException when the two counts differ.
     */
    public static void requireParallelTargets(final int documentCount, final int targetCount) {

        if (targetCount != documentCount) {

            throw new InvalidInputException("Bulk patch request carries "
                + documentCount
                + " patch documents but "
                + targetCount
                + " target identifiers — the two lists must be parallel-indexed");
        }
    }
}
