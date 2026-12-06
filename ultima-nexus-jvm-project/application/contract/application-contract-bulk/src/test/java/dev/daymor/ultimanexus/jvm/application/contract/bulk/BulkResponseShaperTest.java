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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link BulkResponseShaper} — the vendor-neutral
 * representation shaping that turns a {@link BulkResult} into a
 * {@link BulkResponseBody}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BulkResponseShaperTest {

    /** HTTP {@code 400 Bad Request} — the per-item error status fixture. */
    private static final int BAD_REQUEST = 400;

    /** Echoed idempotency-key fixture. */
    private static final String KEY = "key-1";

    /** Client-id fixture for the first item. */
    private static final String REF_A = "ref-a";

    /** Client-id fixture for the second item. */
    private static final String REF_B = "ref-b";

    /** Per-item error message fixture. */
    private static final String BLANK = "blank";

    @Test
    void shouldKeepItemPayloadsUnderFullRepresentation() {

        final BulkResult<String> result
            = BulkResult.of(List.of(BulkItemOutcome.success(0, REF_A, BulkItemStatus.CREATED, "A"),
                BulkItemOutcome.success(1, null, BulkItemStatus.CREATED, "B")), KEY);

        final BulkResponseBody body = BulkResponseShaper.shape(result, BulkReturnRepresentation.FULL);

        assertThat(body.successCount()).isEqualTo(2);
        assertThat(body.affectedRows()).isEqualTo(2);
        assertThat(body.idempotencyKey()).isEqualTo(KEY);
        assertThat(body.outcomes()).first().satisfies(outcome -> assertThat(outcome.item()).isEqualTo("A"));
    }

    @Test
    void shouldStripItemPayloadsUnderMinimalRepresentation() {

        final BulkResult<String> result
            = BulkResult.of(List.of(BulkItemOutcome.success(0, null, BulkItemStatus.CREATED, "A"),
                BulkItemOutcome.failure(1, null, BulkItemError.of(BAD_REQUEST, BLANK))), null);

        final BulkResponseBody body = BulkResponseShaper.shape(result, BulkReturnRepresentation.MINIMAL);

        assertThat(body.outcomes()).hasSize(2);
        assertThat(body.outcomes().get(0).item()).isNull();
        assertThat(body.outcomes().get(0).status()).isEqualTo(BulkItemStatus.CREATED);
        assertThat(body.outcomes().get(1).status()).isEqualTo(BulkItemStatus.FAILED);
        assertThat(body.outcomes().get(1).error()).isNotNull();
    }

    @Test
    void shouldReportAffectedRowsWithEmptyOutcomesForFilteredWrite() {

        final int affected = 1247;

        final BulkResponseBody body
            = BulkResponseShaper.shape(BulkResult.filtered(affected), BulkReturnRepresentation.FULL);

        assertThat(body.outcomes()).isEmpty();
        assertThat(body.affectedRows()).isEqualTo(affected);
    }

    @Test
    void shouldStripItemPayloadsUnderHeadersOnlyRepresentation() {

        final BulkResult<String> result
            = BulkResult.of(List.of(BulkItemOutcome.success(0, REF_A, BulkItemStatus.CREATED, "A"),
                BulkItemOutcome.success(1, REF_B, BulkItemStatus.UPDATED, "B")), KEY);

        final BulkResponseBody body = BulkResponseShaper.shape(result, BulkReturnRepresentation.HEADERS_ONLY);

        assertThat(body.outcomes()).hasSize(2);
        assertThat(body.outcomes().get(0).item()).isNull();
        assertThat(body.outcomes().get(1).item()).isNull();
    }

    @Test
    void shouldPreserveIndexClientIdAndErrorWhenStrippingItemsUnderMinimal() {

        final BulkItemError error = BulkItemError.of(BAD_REQUEST, BLANK);
        final BulkResult<String> result
            = BulkResult.of(List.of(BulkItemOutcome.success(0, REF_A, BulkItemStatus.CREATED, "A"),
                BulkItemOutcome.failure(1, REF_B, error)), KEY);

        final BulkResponseBody body = BulkResponseShaper.shape(result, BulkReturnRepresentation.MINIMAL);

        assertThat(body.outcomes().get(0).index()).isZero();
        assertThat(body.outcomes().get(0).clientId()).isEqualTo(REF_A);
        assertThat(body.outcomes().get(0).error()).isNull();
        assertThat(body.outcomes().get(1).index()).isEqualTo(1);
        assertThat(body.outcomes().get(1).clientId()).isEqualTo(REF_B);
        assertThat(body.outcomes().get(1).error()).isEqualTo(error);
    }

    @Test
    void shouldPreserveSummaryCountsWhenStrippingItems() {

        final BulkResult<String> result
            = BulkResult.of(List.of(BulkItemOutcome.success(0, null, BulkItemStatus.CREATED, "A"),
                BulkItemOutcome.success(1, null, BulkItemStatus.SKIPPED, "B"),
                BulkItemOutcome.failure(2, null, BulkItemError.of(BAD_REQUEST, BLANK))), KEY);

        final BulkResponseBody body = BulkResponseShaper.shape(result, BulkReturnRepresentation.MINIMAL);

        assertThat(body.successCount()).isEqualTo(2);
        assertThat(body.failureCount()).isEqualTo(1);
        assertThat(body.affectedRows()).isEqualTo(1);
        assertThat(body.idempotencyKey()).isEqualTo(KEY);
    }

    @Test
    void shouldEchoIdempotencyKeyForFilteredWriteUnderMinimalRepresentation() {

        final int affected = 5;

        final BulkResponseBody body
            = BulkResponseShaper.shape(BulkResult.filtered(affected, KEY), BulkReturnRepresentation.MINIMAL);

        assertThat(body.outcomes()).isEmpty();
        assertThat(body.affectedRows()).isEqualTo(affected);
        assertThat(body.successCount()).isEqualTo(1);
        assertThat(body.failureCount()).isZero();
        assertThat(body.idempotencyKey()).isEqualTo(KEY);
    }

    @Test
    void shouldThrowWhenResultIsNull() {

        assertThatThrownBy(() -> BulkResponseShaper.shape(null, BulkReturnRepresentation.FULL))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("result");
    }

    @Test
    void shouldThrowWhenRepresentationIsNull() {

        final BulkResult<String> result = BulkResult.filtered(1);

        assertThatThrownBy(() -> BulkResponseShaper.shape(result, null)).isInstanceOf(NullPointerException.class)
            .hasMessage("representation");
    }
}
