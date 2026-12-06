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

package dev.daymor.ultimanexus.jvm.application.contract.schedule;

import java.time.Duration;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ScheduleDefinition}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ScheduleDefinitionTest {

    /** The zone the cron fixtures are evaluated in. */
    private static final ZoneId ZONE = ZoneId.of("UTC");

    /** A valid nightly cron expression. */
    private static final String NIGHTLY = "0 0 2 * * *";

    /** The schedule name used across the fixtures. */
    private static final String NAME = "nightly-expiry";

    /** The name of the interval-based fixture. */
    private static final String POLL = "poll";

    @Test
    void shouldCarryCronCadenceWhenBuiltFromCronFactory() {

        final ScheduleDefinition definition = ScheduleDefinition.cron(NAME, NIGHTLY, ZONE, Duration.ZERO);

        assertThat(definition.kind()).isEqualTo(ScheduleKind.CRON);
        assertThat(definition.cron()).isEqualTo(NIGHTLY);
        assertThat(definition.zone()).isEqualTo(ZONE);
        assertThat(definition.interval()).isNull();
    }

    @Test
    void shouldDefaultToSkipWhenBuiltFromFixedRateFactory() {

        final ScheduleDefinition definition
            = ScheduleDefinition.fixedRate("rebuild", Duration.ofHours(1), Duration.ZERO);

        assertThat(definition.kind()).isEqualTo(ScheduleKind.FIXED_RATE);
        assertThat(definition.interval()).isEqualTo(Duration.ofHours(1));
        assertThat(definition.overrunPolicy()).isEqualTo(OverrunPolicy.SKIP);
    }

    @Test
    void shouldDefaultToConcurrentWhenBuiltFromFixedDelayFactory() {

        final ScheduleDefinition definition
            = ScheduleDefinition.fixedDelay(POLL, Duration.ofSeconds(30), Duration.ZERO);

        assertThat(definition.kind()).isEqualTo(ScheduleKind.FIXED_DELAY);
        assertThat(definition.overrunPolicy()).isEqualTo(OverrunPolicy.CONCURRENT);
    }

    @Test
    void shouldReplacePolicyWhenWithOverrunPolicyApplied() {

        final ScheduleDefinition original = ScheduleDefinition.fixedDelay(POLL, Duration.ofSeconds(30), Duration.ZERO);

        final ScheduleDefinition adjusted = original.withOverrunPolicy(OverrunPolicy.SKIP);

        assertThat(adjusted.overrunPolicy()).isEqualTo(OverrunPolicy.SKIP);
        assertThat(adjusted.interval()).isEqualTo(original.interval());
        assertThat(original.overrunPolicy()).isEqualTo(OverrunPolicy.CONCURRENT);
    }

    @Test
    void shouldRejectBlankName() {

        assertThatThrownBy(() -> ScheduleDefinition.cron("  ", NIGHTLY, ZONE, Duration.ZERO))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("must not be blank");
    }

    @Test
    void shouldRejectCronKindWithoutExpression() {

        assertThatThrownBy(
            () -> new ScheduleDefinition(NAME, ScheduleKind.CRON, null, ZONE, null, Duration.ZERO, OverrunPolicy.SKIP))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("carries no expression");
    }

    @Test
    void shouldRejectCronKindCarryingAnInterval() {

        assertThatThrownBy(() -> new ScheduleDefinition(NAME, ScheduleKind.CRON, NIGHTLY, ZONE, Duration.ofMinutes(1),
            Duration.ZERO, OverrunPolicy.SKIP)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("must not also carry an interval");
    }

    @Test
    void shouldRejectIntervalKindCarryingCronExpression() {

        assertThatThrownBy(() -> new ScheduleDefinition(NAME, ScheduleKind.FIXED_RATE, NIGHTLY, null,
            Duration.ofMinutes(1), Duration.ZERO, OverrunPolicy.SKIP)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("must not also carry a cron expression");
    }

    @Test
    void shouldRejectNonPositiveInterval() {

        assertThatThrownBy(() -> ScheduleDefinition.fixedRate(NAME, Duration.ZERO, Duration.ZERO))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("positive interval");
    }

    @Test
    void shouldRejectNegativeInitialDelay() {

        assertThatThrownBy(() -> ScheduleDefinition.cron(NAME, NIGHTLY, ZONE, Duration.ofSeconds(-1)))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("negative initial delay");
    }
}
