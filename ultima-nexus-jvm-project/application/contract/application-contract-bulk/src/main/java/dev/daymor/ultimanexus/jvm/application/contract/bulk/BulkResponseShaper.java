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

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Shapes a {@link BulkResult} into the vendor-neutral
 * {@link BulkResponseBody}, applying the requested
 * {@link BulkReturnRepresentation}.
 *
 * <p>
 * This is the <em>representation</em> half of bulk-response
 * production — deciding which fields the body carries — and it is
 * a pure contract-layer concern with no transport (HTTP) coupling.
 * The adapter layer composes it into its output pipeline so a
 * generated bulk input-adapter produces a {@link BulkResponseBody}
 * directly; the infrastructure web layer then performs only the
 * thin transport mapping (status code, {@code ResponseEntity},
 * headers-only header projection) on top.
 * </p>
 *
 * <p>
 * {@link BulkReturnRepresentation#FULL} keeps every outcome intact;
 * {@link BulkReturnRepresentation#MINIMAL} and
 * {@link BulkReturnRepresentation#HEADERS_ONLY} strip the
 * {@code item} payload from each outcome (the latter additionally
 * has its body suppressed by the web layer). The summary counts
 * are always preserved.
 * </p>
 *
 * {@snippet :
 *
 * BulkResponseBody body = BulkResponseShaper.shape(result, BulkReturnRepresentation.MINIMAL);
 * }
 *
 * @author Malcolm Rozé
 * @see    BulkResponseBody
 * @see    BulkReturnRepresentation
 * @since  0.9.0
 */
public final class BulkResponseShaper {

    private BulkResponseShaper() {

        // Not instantiable
    }

    /**
     * Shapes {@code result} into a {@link BulkResponseBody} per
     * {@code representation}.
     *
     * @param  result         the bulk or filtered-write result;
     *                        never {@code null}.
     * @param  representation the requested body shape; never
     *                        {@code null}.
     * @return                the vendor-neutral response body.
     */
    public static BulkResponseBody shape(final BulkResult<?> result, final BulkReturnRepresentation representation) {

        Objects.requireNonNull(result, "result");
        Objects.requireNonNull(representation, "representation");
        final List<BulkItemOutcome<?>> outcomes = projectOutcomes(result.outcomes(), representation);
        return new BulkResponseBody(result.successCount(), result.failureCount(), result.affectedRows(),
            result.idempotencyKey(), outcomes);
    }

    private static List<BulkItemOutcome<?>> projectOutcomes(
        final List<? extends BulkItemOutcome<?>> outcomes, final BulkReturnRepresentation representation) {

        if (representation == BulkReturnRepresentation.FULL) {

            return List.copyOf(outcomes);
        }
        final List<BulkItemOutcome<?>> stripped = new ArrayList<>(outcomes.size());

        for (final BulkItemOutcome<?> outcome: outcomes) {

            stripped.add(
                new BulkItemOutcome<>(outcome.index(), outcome.clientId(), outcome.status(), null, outcome.error()));
        }
        return stripped;
    }
}
