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

package dev.daymor.ultimanexus.jvm.processor.common.schedule;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ScheduleDirective} — the cadence predicates and the
 * null-validation performed by the canonical constructor.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ScheduleDirectiveTest {

    /** A cron expression firing nightly at 02:00. */
    private static final String NIGHTLY_CRON = "0 0 2 * * *";

    /** The method name shared by the fixtures. */
    private static final String METHOD = "expireStale";

    /** A logical schedule name distinct from the method name. */
    private static final String SCHEDULE_NAME = "nightly";

    /** A time-zone id used by the zone fixture. */
    private static final String ZONE = "Europe/Paris";

    /** The cadence value meaning "unset". */
    private static final long UNSET = -1;

    /** A positive cadence interval in milliseconds. */
    private static final long INTERVAL = 5_000;

    /** A second, distinct positive cadence interval in milliseconds. */
    private static final long OTHER_INTERVAL = 7_000;

    /** An initial delay in milliseconds. */
    private static final long INITIAL_DELAY = 30_000;

    private static ScheduleDirective directive(final String cron, final long fixedRate, final long fixedDelay) {

        return new ScheduleDirective(METHOD, METHOD, cron, fixedRate, fixedDelay, 0, "");
    }

    @Test
    void shouldReportCronWhenExpressionDeclared() {

        final ScheduleDirective subject = directive(NIGHTLY_CRON, UNSET, UNSET);

        assertThat(subject.isCron()).isTrue();
        assertThat(subject.isFixedRate()).isFalse();
        assertThat(subject.isFixedDelay()).isFalse();
        assertThat(subject.hasCadence()).isTrue();
    }

    @Test
    void shouldReportFixedRateWhenPositiveRateDeclared() {

        final ScheduleDirective subject = directive("", INTERVAL, UNSET);

        assertThat(subject.isFixedRate()).isTrue();
        assertThat(subject.isCron()).isFalse();
        assertThat(subject.isFixedDelay()).isFalse();
        assertThat(subject.hasCadence()).isTrue();
    }

    @Test
    void shouldReportFixedDelayWhenPositiveDelayDeclared() {

        final ScheduleDirective subject = directive("", UNSET, INTERVAL);

        assertThat(subject.isFixedDelay()).isTrue();
        assertThat(subject.isCron()).isFalse();
        assertThat(subject.isFixedRate()).isFalse();
        assertThat(subject.hasCadence()).isTrue();
    }

    @Test
    void shouldPreferCronWhenSeveralCadencesDeclared() {

        final ScheduleDirective subject = directive(NIGHTLY_CRON, INTERVAL, OTHER_INTERVAL);

        assertThat(subject.isCron()).isTrue();
        assertThat(subject.isFixedRate()).isFalse();
        assertThat(subject.isFixedDelay()).isFalse();
    }

    @Test
    void shouldPreferFixedRateOverFixedDelayWhenBothDeclared() {

        final ScheduleDirective subject = directive("", INTERVAL, OTHER_INTERVAL);

        assertThat(subject.isFixedRate()).isTrue();
        assertThat(subject.isFixedDelay()).isFalse();
    }

    @Test
    void shouldReportNoCadenceWhenNoneDeclared() {

        final ScheduleDirective subject = new ScheduleDirective(METHOD, SCHEDULE_NAME, "", UNSET, UNSET, 0, "");

        assertThat(subject.hasCadence()).isFalse();
        assertThat(subject.isCron()).isFalse();
        assertThat(subject.isFixedRate()).isFalse();
        assertThat(subject.isFixedDelay()).isFalse();
    }

    @Test
    void shouldReportNoCadenceWhenIntervalsAreZero() {

        final ScheduleDirective subject = directive("", 0, 0);

        assertThat(subject.hasCadence()).isFalse();
    }

    @Test
    void shouldRejectNullMethodName() {

        assertThatThrownBy(() -> new ScheduleDirective(null, METHOD, "", UNSET, UNSET, 0, ""))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("methodName");
    }

    @Test
    void shouldRejectNullName() {

        assertThatThrownBy(() -> new ScheduleDirective(METHOD, null, "", UNSET, UNSET, 0, ""))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("name");
    }

    @Test
    void shouldRejectNullCron() {

        assertThatThrownBy(() -> new ScheduleDirective(METHOD, METHOD, null, UNSET, UNSET, 0, ""))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("cron");
    }

    @Test
    void shouldRejectNullZone() {

        assertThatThrownBy(() -> new ScheduleDirective(METHOD, METHOD, "", UNSET, UNSET, 0, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("zone");
    }

    @Test
    void shouldCarryTheDeclaredZoneAndInitialDelay() {

        final ScheduleDirective subject
            = new ScheduleDirective(METHOD, SCHEDULE_NAME, NIGHTLY_CRON, UNSET, UNSET, INITIAL_DELAY, ZONE);

        assertThat(subject.zone()).isEqualTo(ZONE);
        assertThat(subject.initialDelay()).isEqualTo(INITIAL_DELAY);
        assertThat(subject.name()).isEqualTo(SCHEDULE_NAME);
        assertThat(subject.methodName()).isEqualTo(METHOD);
    }
}
