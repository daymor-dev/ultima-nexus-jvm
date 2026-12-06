/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.ModelQuota;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.QuotaStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The allowance read from the embedding model's quota.
 */
@DisplayName("QuotaEmbeddingBudget")
class QuotaEmbeddingBudgetTest {

    /** When the daily quota resets. */
    private static final Instant RESET = Instant.parse("2026-11-14T00:00:00Z");

    /** Until when the model is spaced out. */
    private static final Instant BLOCKED = Instant.parse("2026-11-13T12:01:00Z");

    /** The requests kept for searches. */
    private static final int RESERVE = 5;

    /** The daily limit. */
    private static final int LIMIT = 100;

    /** The requests left beyond the reserve. */
    private static final int LEFT = 7;

    private static IndexAllowance allowance(final int remaining, final Instant blockedUntil) {

        final ModelQuota embedding = new ModelQuota("embed", LIMIT - remaining, remaining, LIMIT, RESET, blockedUntil);

        return new QuotaEmbeddingBudget(() -> Mono.just(new QuotaStatus(List.of(), embedding, false, null)), RESERVE)
            .allowance()
            .block();
    }

    @Test
    @DisplayName("should allow the requests left minus the reserve")
    void shouldAllowRemainingMinusReserve() {

        assertThat(allowance(RESERVE + LEFT, null)).isEqualTo(new IndexAllowance(LEFT, null));
    }

    @Test
    @DisplayName("should allow nothing until the reset once only the reserve is left")
    void shouldAllowNothingUntilTheResetWhenOnlyTheReserveIsLeft() {

        assertThat(allowance(RESERVE, null)).isEqualTo(IndexAllowance.none(RESET));
        assertThat(allowance(0, null)).isEqualTo(IndexAllowance.none(RESET));
    }

    @Test
    @DisplayName("should allow nothing until the spacing ends while the model is briefly blocked")
    void shouldAllowNothingUntilTheBlockEndsWhenBlocked() {

        assertThat(allowance(LIMIT / 2, BLOCKED)).isEqualTo(IndexAllowance.none(BLOCKED));
    }

    @Test
    @DisplayName("should refuse a negative reserve")
    void shouldRefuseNegativeReserve() {

        assertThatThrownBy(() -> new QuotaEmbeddingBudget(Mono::empty, -1))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
