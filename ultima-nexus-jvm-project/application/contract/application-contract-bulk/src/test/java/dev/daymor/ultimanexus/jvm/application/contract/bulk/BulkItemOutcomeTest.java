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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link BulkItemOutcome} factory methods and the
 * success/failure invariant enforced by the canonical
 * constructor.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BulkItemOutcomeTest {

    /** Sample item value used as the "resulting entity" payload. */
    private static final String ITEM = "company";

    /** Sample client-supplied per-item identifier. */
    private static final String CLIENT_ID = "client-ref-a";

    /** Sample failure error reused across these tests. */
    private static final BulkItemError ERROR = BulkItemError.of(400, "name must not be blank");

    @Test
    void shouldBuildSuccessfulOutcome() {

        final BulkItemOutcome<String> outcome = BulkItemOutcome.success(0, CLIENT_ID, BulkItemStatus.CREATED, ITEM);

        assertThat(outcome.index()).isZero();
        assertThat(outcome.clientId()).isEqualTo(CLIENT_ID);
        assertThat(outcome.status()).isEqualTo(BulkItemStatus.CREATED);
        assertThat(outcome.item()).isEqualTo(ITEM);
        assertThat(outcome.error()).isNull();
        assertThat(outcome.isSuccess()).isTrue();
    }

    @Test
    void shouldBuildFailedOutcome() {

        final BulkItemOutcome<String> outcome = BulkItemOutcome.failure(1, null, ERROR);

        assertThat(outcome.index()).isEqualTo(1);
        assertThat(outcome.clientId()).isNull();
        assertThat(outcome.status()).isEqualTo(BulkItemStatus.FAILED);
        assertThat(outcome.item()).isNull();
        assertThat(outcome.error()).isEqualTo(ERROR);
        assertThat(outcome.isSuccess()).isFalse();
    }

    @Test
    void shouldRejectNegativeIndex() {

        assertThatThrownBy(() -> BulkItemOutcome.success(-1, null, BulkItemStatus.CREATED, ITEM))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("index");
    }

    @Test
    void shouldRejectNullStatus() {

        assertThatNullPointerException().isThrownBy(() -> new BulkItemOutcome<>(0, null, null, ITEM, null))
            .withMessageContaining("status");
    }

    @Test
    void shouldRejectFailedOutcomeWithoutError() {

        assertThatThrownBy(() -> new BulkItemOutcome<>(0, null, BulkItemStatus.FAILED, null, null))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("FAILED");
    }

    @Test
    void shouldRejectNonFailedOutcomeCarryingAnError() {

        assertThatThrownBy(() -> new BulkItemOutcome<>(0, null, BulkItemStatus.CREATED, ITEM, ERROR))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("non-FAILED");
    }

    @Test
    void shouldMapSuccessItemPreservingMetadata() {

        final BulkItemOutcome<String> outcome = BulkItemOutcome.success(2, CLIENT_ID, BulkItemStatus.UPDATED, ITEM);

        final BulkItemOutcome<Integer> mapped = outcome.map(String::length);

        assertThat(mapped.index()).isEqualTo(2);
        assertThat(mapped.clientId()).isEqualTo(CLIENT_ID);
        assertThat(mapped.status()).isEqualTo(BulkItemStatus.UPDATED);
        assertThat(mapped.item()).isEqualTo(ITEM.length());
        assertThat(mapped.error()).isNull();
    }

    @Test
    void shouldMapFailedOutcomeWithoutInvokingMapper() {

        final BulkItemOutcome<String> outcome = BulkItemOutcome.failure(1, null, ERROR);

        final BulkItemOutcome<Integer> mapped = outcome.map(item -> {

            throw new AssertionError("mapper must not run for a failed outcome");
        });

        assertThat(mapped.status()).isEqualTo(BulkItemStatus.FAILED);
        assertThat(mapped.item()).isNull();
        assertThat(mapped.error()).isEqualTo(ERROR);
    }

    @Test
    void shouldRejectNullMapper() {

        final BulkItemOutcome<String> outcome = BulkItemOutcome.success(0, null, BulkItemStatus.CREATED, ITEM);

        assertThatNullPointerException().isThrownBy(() -> outcome.map(null)).withMessageContaining("mapper");
    }
}
