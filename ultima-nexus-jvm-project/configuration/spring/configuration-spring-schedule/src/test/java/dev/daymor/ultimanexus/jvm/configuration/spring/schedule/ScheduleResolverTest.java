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

package dev.daymor.ultimanexus.jvm.configuration.spring.schedule;

import java.time.Duration;
import java.time.ZoneId;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.OverrunPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleKind;
import dev.daymor.ultimanexus.jvm.configuration.spring.schedule.ScheduleProperties.LockProperties;
import dev.daymor.ultimanexus.jvm.configuration.spring.schedule.ScheduleProperties.Principal;
import dev.daymor.ultimanexus.jvm.configuration.spring.schedule.ScheduleProperties.TaskProperties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ScheduleResolver}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ScheduleResolverTest {

    /** The run timeout of a default configuration. */
    private static final Duration DEFAULT_RUN_TIMEOUT = Duration.ofMinutes(10);

    /** The default cluster-lock settings the resolver fixtures carry. */
    private static final LockProperties DEFAULT_LOCK = new LockProperties(DEFAULT_RUN_TIMEOUT);

    /** The default principal the resolver fixtures carry. */
    private static final Principal DEFAULT_PRINCIPAL = new Principal("anonymous", Set.of());

    /** The schedule name used across the fixtures. */
    private static final String NAME = "nightly-expiry";

    /** The cadence declared in code. */
    private static final String DECLARED_CRON = "0 0 2 * * *";

    /** The cadence an operator configures instead. */
    private static final String CONFIGURED_CRON = "0 0 3 * * *";

    /** The zone the declared cadence is evaluated in. */
    private static final ZoneId ZONE = ZoneId.of("UTC");

    /** The zone an operator configures instead. */
    private static final String CONFIGURED_ZONE = "Europe/Paris";

    /** The delay an operator configures. */
    private static final Duration CONFIGURED_DELAY = Duration.ofSeconds(15);

    /** The rate an operator configures. */
    private static final Duration CONFIGURED_RATE = Duration.ofMinutes(5);

    /** The initial delay an operator configures. */
    private static final Duration CONFIGURED_INITIAL_DELAY = Duration.ofSeconds(10);

    /** The schedule as declared in code. */
    private static final ScheduleDefinition DECLARED
        = ScheduleDefinition.cron(NAME, DECLARED_CRON, ZONE, Duration.ZERO);

    @Test
    void shouldKeepDeclaredCadenceWhenNothingConfigured() {

        final Optional<ScheduleDefinition> resolved = ScheduleResolver.resolve(DECLARED, properties(Map.of()));

        assertThat(resolved).contains(DECLARED);
    }

    @Test
    void shouldRegisterNothingWhenSchedulingDisabledGlobally() {

        final Optional<ScheduleDefinition> resolved = ScheduleResolver.resolve(DECLARED,
            new ScheduleProperties(false, Map.of(), DEFAULT_LOCK, DEFAULT_PRINCIPAL, DEFAULT_RUN_TIMEOUT));

        assertThat(resolved).isEmpty();
    }

    @Test
    void shouldRegisterNothingWhenSingleScheduleDisabled() {

        final TaskProperties task = new TaskProperties(false, null, null, null, null, null, null);

        final Optional<ScheduleDefinition> resolved
            = ScheduleResolver.resolve(DECLARED, properties(Map.of(NAME, task)));

        assertThat(resolved).isEmpty();
    }

    @Test
    void shouldPreferConfiguredCronOverDeclaredCron() {

        final TaskProperties task = new TaskProperties(true, CONFIGURED_CRON, null, null, null, null, null);

        final ScheduleDefinition resolved
            = ScheduleResolver.resolve(DECLARED, properties(Map.of(NAME, task))).orElseThrow();

        assertThat(resolved.cron()).isEqualTo(CONFIGURED_CRON);
        assertThat(resolved.kind()).isEqualTo(ScheduleKind.CRON);
    }

    @Test
    void shouldReplaceCronCadenceWithConfiguredFixedDelay() {

        final TaskProperties task = new TaskProperties(true, null, null, CONFIGURED_DELAY, null, null, null);

        final ScheduleDefinition resolved
            = ScheduleResolver.resolve(DECLARED, properties(Map.of(NAME, task))).orElseThrow();

        assertThat(resolved.kind()).isEqualTo(ScheduleKind.FIXED_DELAY);
        assertThat(resolved.interval()).isEqualTo(CONFIGURED_DELAY);
        assertThat(resolved.cron()).isNull();
    }

    @Test
    void shouldReplaceCronCadenceWithConfiguredFixedRate() {

        final TaskProperties task = new TaskProperties(true, null, CONFIGURED_RATE, null, null, null, null);

        final ScheduleDefinition resolved
            = ScheduleResolver.resolve(DECLARED, properties(Map.of(NAME, task))).orElseThrow();

        assertThat(resolved.kind()).isEqualTo(ScheduleKind.FIXED_RATE);
        assertThat(resolved.interval()).isEqualTo(CONFIGURED_RATE);
    }

    @Test
    void shouldApplyConfiguredZoneToConfiguredCron() {

        final TaskProperties task = new TaskProperties(true, CONFIGURED_CRON, null, null, null, CONFIGURED_ZONE, null);

        final ScheduleDefinition resolved
            = ScheduleResolver.resolve(DECLARED, properties(Map.of(NAME, task))).orElseThrow();

        assertThat(resolved.zone()).isEqualTo(ZoneId.of(CONFIGURED_ZONE));
    }

    @Test
    void shouldKeepDeclaredZoneWhenConfiguredCronOmitsIt() {

        final TaskProperties task = new TaskProperties(true, CONFIGURED_CRON, null, null, null, null, null);

        final ScheduleDefinition resolved
            = ScheduleResolver.resolve(DECLARED, properties(Map.of(NAME, task))).orElseThrow();

        assertThat(resolved.zone()).isEqualTo(ZONE);
    }

    @Test
    void shouldApplyConfiguredInitialDelayWithoutChangingCadence() {

        final TaskProperties task = new TaskProperties(true, null, null, null, CONFIGURED_INITIAL_DELAY, null, null);

        final ScheduleDefinition resolved
            = ScheduleResolver.resolve(DECLARED, properties(Map.of(NAME, task))).orElseThrow();

        assertThat(resolved.initialDelay()).isEqualTo(CONFIGURED_INITIAL_DELAY);
        assertThat(resolved.cron()).isEqualTo(DECLARED_CRON);
    }

    @Test
    void shouldApplyConfiguredOverrunPolicy() {

        final TaskProperties task = new TaskProperties(true, null, null, null, null, null, OverrunPolicy.CONCURRENT);

        final ScheduleDefinition resolved
            = ScheduleResolver.resolve(DECLARED, properties(Map.of(NAME, task))).orElseThrow();

        assertThat(resolved.overrunPolicy()).isEqualTo(OverrunPolicy.CONCURRENT);
        assertThat(resolved.cron()).isEqualTo(DECLARED_CRON);
    }

    @Test
    void shouldLeaveOtherSchedulesUntouched() {

        final TaskProperties task = new TaskProperties(true, CONFIGURED_CRON, null, null, null, null, null);

        final Optional<ScheduleDefinition> resolved
            = ScheduleResolver.resolve(DECLARED, properties(Map.of("another-schedule", task)));

        assertThat(resolved).contains(DECLARED);
    }

    private static ScheduleProperties properties(final Map<String, TaskProperties> tasks) {

        return new ScheduleProperties(true, tasks, DEFAULT_LOCK, DEFAULT_PRINCIPAL, DEFAULT_RUN_TIMEOUT);
    }
}
