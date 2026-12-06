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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link BulkResult} factory methods, count
 * derivation, defensive copying, and the partial-success
 * predicate.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BulkResultTest {

    /** Sample echoed idempotency key. */
    private static final String IDEMPOTENCY_KEY = "7c4d1e2f-aaaa-bbbb-cccc-dddddddddddd";

    /** Sample HTTP status for the reused failure error. */
    private static final int BAD_REQUEST = 400;

    /** Sample affected-row count for the filtered-result tests. */
    private static final int AFFECTED_ROWS = 1247;

    /** Sample failure error reused across these tests. */
    private static final BulkItemError ERROR = BulkItemError.of(BAD_REQUEST, "name must not be blank");

    @Test
    void shouldDeriveCountsFromOutcomes() {

        final List<BulkItemOutcome<String>> outcomes
            = List.of(BulkItemOutcome.success(0, null, BulkItemStatus.CREATED, "a"),
                BulkItemOutcome.success(1, null, BulkItemStatus.SKIPPED, "b"), BulkItemOutcome.failure(2, null, ERROR));

        final BulkResult<String> result = BulkResult.of(outcomes, IDEMPOTENCY_KEY);

        assertThat(result.successCount()).isEqualTo(2);
        assertThat(result.failureCount()).isEqualTo(1);
        assertThat(result.affectedRows()).isEqualTo(1);
        assertThat(result.idempotencyKey()).isEqualTo(IDEMPOTENCY_KEY);
        assertThat(result.isPartialSuccess()).isTrue();
        assertThat(result.allSucceeded()).isFalse();
    }

    @Test
    void shouldReportAllSucceededWhenNoFailures() {

        final BulkResult<String> result
            = BulkResult.of(List.of(BulkItemOutcome.success(0, null, BulkItemStatus.CREATED, "a")), null);

        assertThat(result.allSucceeded()).isTrue();
        assertThat(result.isPartialSuccess()).isFalse();
        assertThat(result.idempotencyKey()).isNull();
    }

    @Test
    void shouldBuildFilteredResultWithEmptyOutcomes() {

        final BulkResult<String> result = BulkResult.filtered(AFFECTED_ROWS);

        assertThat(result.outcomes()).isEmpty();
        assertThat(result.successCount()).isEqualTo(1);
        assertThat(result.failureCount()).isZero();
        assertThat(result.affectedRows()).isEqualTo(AFFECTED_ROWS);
        assertThat(result.idempotencyKey()).isNull();
    }

    @Test
    void shouldReportZeroSuccessForFilteredNoOp() {

        final BulkResult<String> result = BulkResult.filtered(0, IDEMPOTENCY_KEY);

        assertThat(result.successCount()).isZero();
        assertThat(result.affectedRows()).isZero();
        assertThat(result.idempotencyKey()).isEqualTo(IDEMPOTENCY_KEY);
    }

    @Test
    void shouldDefensivelyCopyOutcomes() {

        final List<BulkItemOutcome<String>> mutable = new ArrayList<>();
        mutable.add(BulkItemOutcome.success(0, null, BulkItemStatus.CREATED, "a"));

        final BulkResult<String> result = new BulkResult<>(mutable, 1, 0, 1, null);
        mutable.add(BulkItemOutcome.success(1, null, BulkItemStatus.CREATED, "b"));

        assertThat(result.outcomes()).hasSize(1);
    }

    @Test
    void shouldRejectNullOutcomes() {

        assertThatNullPointerException().isThrownBy(() -> new BulkResult<>(null, 0, 0, 0, null))
            .withMessageContaining("outcomes");
    }

    @Test
    void shouldRejectNegativeCounts() {

        assertThatThrownBy(() -> new BulkResult<>(List.of(), -1, 0, 0, null))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("negative");
    }

    @Test
    void shouldMapSuccessItemsPreservingCountsAndKey() {

        final List<BulkItemOutcome<String>> outcomes = List.of(
            BulkItemOutcome.success(0, null, BulkItemStatus.CREATED, "ab"), BulkItemOutcome.failure(1, null, ERROR));
        final BulkResult<String> result = BulkResult.of(outcomes, IDEMPOTENCY_KEY);

        final BulkResult<Integer> mapped = result.map(String::length);

        assertThat(mapped.successCount()).isEqualTo(1);
        assertThat(mapped.failureCount()).isEqualTo(1);
        assertThat(mapped.affectedRows()).isEqualTo(1);
        assertThat(mapped.idempotencyKey()).isEqualTo(IDEMPOTENCY_KEY);
        assertThat(mapped.outcomes().get(0).item()).isEqualTo(2);
        assertThat(mapped.outcomes().get(1).item()).isNull();
        assertThat(mapped.outcomes().get(1).error()).isEqualTo(ERROR);
    }

    @Test
    void shouldMapFilteredResultToEmptyOutcomesPreservingCounts() {

        final BulkResult<String> result = BulkResult.filtered(AFFECTED_ROWS, IDEMPOTENCY_KEY);

        final BulkResult<Integer> mapped = result.map(String::length);

        assertThat(mapped.outcomes()).isEmpty();
        assertThat(mapped.affectedRows()).isEqualTo(AFFECTED_ROWS);
        assertThat(mapped.idempotencyKey()).isEqualTo(IDEMPOTENCY_KEY);
    }

    @Test
    void shouldRejectNullMapper() {

        final BulkResult<String> result = BulkResult.filtered(AFFECTED_ROWS);

        assertThatNullPointerException().isThrownBy(() -> result.map(null)).withMessageContaining("mapper");
    }
}
