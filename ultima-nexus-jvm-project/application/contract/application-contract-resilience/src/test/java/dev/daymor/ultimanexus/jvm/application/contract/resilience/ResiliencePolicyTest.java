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

package dev.daymor.ultimanexus.jvm.application.contract.resilience;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ResiliencePolicy} covering validation and the derived
 * limit predicates.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ResiliencePolicyTest {

    /** The policy name used across the tests. */
    private static final String STRICT = "strict";

    /** A representative concurrency bound. */
    private static final int LIMIT = 8;

    /** A representative acquire timeout. */
    private static final Duration ACQUIRE = Duration.ofMillis(50);

    /** A representative call timeout. */
    private static final Duration BUDGET = Duration.ofSeconds(2);

    @Test
    void shouldReportBoundedAndTimedWhenBothLimitsSet() {

        final ResiliencePolicy policy = new ResiliencePolicy(STRICT, LIMIT, ACQUIRE, BUDGET);

        assertThat(policy.bounded()).isTrue();
        assertThat(policy.timed()).isTrue();
        assertThat(policy.hasAnyLimit()).isTrue();
    }

    @Test
    void shouldReportNoLimitWhenUnboundedAndUntimed() {

        final ResiliencePolicy policy = ResiliencePolicy.inert();

        assertThat(policy.bounded()).isFalse();
        assertThat(policy.timed()).isFalse();
        assertThat(policy.hasAnyLimit()).isFalse();
    }

    @Test
    void shouldReportSomeLimitWhenOnlyTheCallTimeoutApplies() {

        final ResiliencePolicy policy = new ResiliencePolicy(STRICT, ResiliencePolicy.UNLIMITED, Duration.ZERO, BUDGET);

        assertThat(policy.bounded()).isFalse();
        assertThat(policy.hasAnyLimit()).isTrue();
    }

    @Test
    void shouldRejectBlankName() {

        assertThatThrownBy(() -> new ResiliencePolicy(" ", LIMIT, ACQUIRE, BUDGET))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("name");
    }

    @Test
    void shouldRejectZeroConcurrencyBecauseItWouldAdmitNothing() {

        assertThatThrownBy(() -> new ResiliencePolicy(STRICT, 0, ACQUIRE, BUDGET))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("maxConcurrent");
    }

    @Test
    void shouldRejectNegativeTimeout() {

        assertThatThrownBy(() -> new ResiliencePolicy(STRICT, LIMIT, Duration.ofMillis(-1), BUDGET))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("negative");
    }
}
