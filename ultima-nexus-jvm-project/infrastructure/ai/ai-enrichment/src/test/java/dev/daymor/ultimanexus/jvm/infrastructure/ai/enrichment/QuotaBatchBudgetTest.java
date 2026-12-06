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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.ModelQuota;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.QuotaStatus;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The budget read from the quota status.
 */
@DisplayName("QuotaBatchBudget")
class QuotaBatchBudgetTest {

    /** The instant of the tests. */
    private static final Instant NOW = Instant.parse("2026-11-03T12:00:00Z");

    /** The next reset. */
    private static final Instant RESET = Instant.parse("2026-11-04T00:00:00Z");

    /** The requests kept for interactive use. */
    private static final int RESERVE = 10;

    /** The requests the first model has left. */
    private static final int FIRST_LEFT = 60;

    /** The requests the second model has left, but it is blocked. */
    private static final int BLOCKED_LEFT = 7;

    /** The requests the third model has left. */
    private static final int THIRD_LEFT = 3;

    /** The requests a model has left when the reserve takes them all. */
    private static final int ALMOST_SPENT = 5;

    /** The seconds a model stays blocked. */
    private static final long BLOCK_SECONDS = 60;

    private static ModelQuota quota(final int remaining, final Instant blockedUntil) {

        return new ModelQuota("m", 0, remaining, remaining, RESET, blockedUntil);
    }

    private static Allowance budget(final int reserve, final ModelQuota... models) {

        final QuotaStatus status = QuotaStatus.of(List.of(models), new ModelQuota("embed", 0, 1, 1, RESET, null), NOW);

        return new QuotaBatchBudget(() -> Mono.just(status), reserve).allowance().block();
    }

    @Test
    @DisplayName("should offer the requests left minus the reserve")
    void shouldKeepTheReserveWhenRequestsAreLeft() {

        assertThat(budget(RESERVE, quota(FIRST_LEFT, null)).batches()).isEqualTo(FIRST_LEFT - RESERVE);
    }

    @Test
    @DisplayName("should add the models still available and ignore a blocked one")
    void shouldSumTheAvailableModels() {

        final Allowance allowance = budget(0, quota(ALMOST_SPENT, null),
            quota(BLOCKED_LEFT, NOW.plusSeconds(BLOCK_SECONDS)), quota(THIRD_LEFT, null));

        assertThat(allowance.batches()).isEqualTo(ALMOST_SPENT + THIRD_LEFT);
    }

    @Test
    @DisplayName("should offer nothing, with the resume instant, when the reserve takes everything")
    void shouldOfferNothingWhenTheReserveTakesTheRest() {

        final Allowance allowance = budget(RESERVE, quota(ALMOST_SPENT, null));

        assertThat(allowance.batches()).isZero();
        assertThat(allowance.resumeAt()).isEqualTo(RESET);
    }

    @Test
    @DisplayName("should offer nothing when the quota is exhausted")
    void shouldOfferNothingWhenTheQuotaIsExhausted() {

        final Allowance allowance = budget(0, quota(0, null));

        assertThat(allowance.batches()).isZero();
        assertThat(allowance.resumeAt()).isEqualTo(RESET);
    }
}
