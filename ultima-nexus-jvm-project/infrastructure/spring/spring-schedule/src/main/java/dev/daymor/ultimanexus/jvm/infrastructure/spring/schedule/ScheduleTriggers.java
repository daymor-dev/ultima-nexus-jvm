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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.schedule;

import java.time.Duration;
import java.time.ZoneId;
import java.util.Objects;

import org.springframework.scheduling.Trigger;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.scheduling.support.PeriodicTrigger;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleKind;

/**
 * Turns a neutral {@link ScheduleDefinition} into the Spring {@link Trigger} that evaluates its cadence.
 *
 * <p>
 * A cron cadence becomes a {@link CronTrigger} in the declared zone, a rate or a delay a {@link PeriodicTrigger}
 * with the declared initial delay.
 * </p>
 *
 * {@snippet :
 *
 * Trigger trigger = ScheduleTriggers.of(ScheduleDefinition.fixedDelay("poll", Duration.ofSeconds(30), Duration.ZERO));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ScheduleTriggers {

    private ScheduleTriggers() {

        // Not instantiable
    }

    /**
     * Returns the trigger evaluating {@code definition}'s cadence.
     *
     * @param  definition the declared cadence.
     * @return            the trigger.
     */
    static Trigger of(final ScheduleDefinition definition) {

        if (definition.kind() == ScheduleKind.CRON) {

            return cronTrigger(definition);
        }
        return periodicTrigger(definition);
    }

    private static Trigger cronTrigger(final ScheduleDefinition definition) {

        final String expression = Objects.requireNonNull(definition.cron(), "cron");
        final ZoneId zone = definition.zone();

        if (zone == null) {

            return new CronTrigger(expression);
        }
        return new CronTrigger(expression, zone);
    }

    private static Trigger periodicTrigger(final ScheduleDefinition definition) {

        final Duration interval = Objects.requireNonNull(definition.interval(), "interval");
        final PeriodicTrigger trigger = new PeriodicTrigger(interval);
        trigger.setFixedRate(definition.kind() == ScheduleKind.FIXED_RATE);
        trigger.setInitialDelay(definition.initialDelay());
        return trigger;
    }
}
