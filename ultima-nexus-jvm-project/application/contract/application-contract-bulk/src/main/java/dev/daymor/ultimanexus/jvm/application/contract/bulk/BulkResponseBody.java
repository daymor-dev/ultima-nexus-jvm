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

import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * The serializable body of a bulk or filtered-write response.
 *
 * <p>
 * Produced by {@link BulkResponseShaper} from a {@link BulkResult},
 * this record is the vendor-neutral wire body the adapter layer
 * hands to the web layer; the framework's serializer turns it into
 * JSON, so the stack stays serializer-agnostic. {@link #outcomes()}
 * carries one entry per submitted item for a body-driven operation,
 * in request order, and is empty for a predicate-driven (filtered)
 * operation — which reports only {@link #affectedRows()} since a
 * single {@code UPDATE … WHERE} / {@code DELETE … WHERE} statement
 * has no per-item granularity. Under
 * {@link BulkReturnRepresentation#MINIMAL} the shaper strips the
 * {@code item} payload from each outcome but keeps the index /
 * status / error; under {@link BulkReturnRepresentation#HEADERS_ONLY}
 * the web layer suppresses the body entirely and projects the
 * counts onto response headers.
 * </p>
 *
 * {@snippet :
 *
 * BulkResponseBody bodyDriven = new BulkResponseBody(2, 1, 2, "7c4d1e2f-...",
 *     List.of(BulkItemOutcome.success(0, null, BulkItemStatus.CREATED, a),
 *         BulkItemOutcome.failure(1, null, BulkItemError.of(400, "name must not be blank")),
 *         BulkItemOutcome.success(2, null, BulkItemStatus.CREATED, c)));
 *
 * BulkResponseBody filtered = new BulkResponseBody(1, 0, 1247, null, List.of());
 * }
 *
 * @param  successCount   the number of successfully-processed
 *                        items (or {@code 1} on a successful
 *                        filtered write, {@code 0} on a no-op /
 *                        dry-run).
 * @param  failureCount   the number of failed items ({@code 0} for
 *                        a successful filtered write).
 * @param  affectedRows   the number of rows actually written (or,
 *                        for a dry-run, would have been written);
 *                        never negative.
 * @param  idempotencyKey the echoed {@code Idempotency-Key}
 *                        request header, or {@code null}.
 * @param  outcomes       the per-item outcomes in request order;
 *                        defensively copied; empty for a filtered
 *                        operation.
 * @author                Malcolm Rozé
 * @see                   BulkResponseShaper
 * @since                 0.9.0
 */
public record BulkResponseBody(
    int successCount, int failureCount, int affectedRows, @Nullable String idempotencyKey,
    List<BulkItemOutcome<?>> outcomes) {

    /**
     * Canonical constructor defensively copying {@code outcomes}
     * and validating the counts.
     *
     * @throws NullPointerException     when {@code outcomes} is
     *                                  {@code null}.
     * @throws IllegalArgumentException when any count is negative.
     */
    public BulkResponseBody {

        Objects.requireNonNull(outcomes, "outcomes");
        outcomes = List.copyOf(outcomes);

        if (successCount < 0 || failureCount < 0 || affectedRows < 0) {

            throw new IllegalArgumentException("counts must not be negative (successCount="
                + successCount
                + ", failureCount="
                + failureCount
                + ", affectedRows="
                + affectedRows
                + ")");
        }
    }
}
