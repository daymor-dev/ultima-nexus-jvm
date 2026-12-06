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
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.OverrunPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleDefinition;
import dev.daymor.ultimanexus.jvm.configuration.spring.schedule.ScheduleProperties.TaskProperties;

/**
 * Merges a schedule declared in code with the overrides configured for its
 * name.
 *
 * <p>
 * The declaration fixes the identity and the default cadence; configuration
 * has the last word, so an operator can retune a task per environment without
 * touching the build. A configured cadence replaces the declared one
 * wholesale rather than merging component by component, which keeps the result
 * unambiguous: a name configured with a cron expression is cron-based even if
 * it was declared with a fixed rate.
 * </p>
 *
 * {@snippet :
 *
 * Optional<ScheduleDefinition> resolved = ScheduleResolver.resolve(declared, properties);
 * resolved.ifPresent(definition -> port.register(definition, task));
 * }
 *
 * @author Malcolm Rozé
 * @see    ScheduleProperties
 * @since  0.9.0
 */
public final class ScheduleResolver {

    private ScheduleResolver() {

        // Not instantiable
    }

    /**
     * Returns the effective definition for {@code declared}, or empty when
     * configuration disables it.
     *
     * @param  declared   the schedule as declared in code
     * @param  properties the configured schedule surface
     * @return            the effective definition.
     */
    public static
        Optional<ScheduleDefinition> resolve(final ScheduleDefinition declared, final ScheduleProperties properties) {

        if (!properties.enabled()) {

            return Optional.empty();
        }
        final TaskProperties task = properties.tasks().get(declared.name());

        if (task == null) {

            return Optional.of(declared);
        }
        return resolveConfigured(declared, task);
    }

    private static
        Optional<ScheduleDefinition> resolveConfigured(final ScheduleDefinition declared, final TaskProperties task) {

        if (!task.enabled()) {

            return Optional.empty();
        }
        return Optional.of(merge(declared, task));
    }

    private static ScheduleDefinition merge(final ScheduleDefinition declared, final TaskProperties task) {

        final ScheduleDefinition cadence = cadenceOf(declared, task, initialDelayOf(declared, task));
        final OverrunPolicy policy = task.overrunPolicy();

        if (policy == null) {

            return cadence;
        }
        return cadence.withOverrunPolicy(policy);
    }

    private static Duration initialDelayOf(final ScheduleDefinition declared, final TaskProperties task) {

        final Duration configured = task.initialDelay();

        if (configured == null) {

            return declared.initialDelay();
        }
        return configured;
    }

    private static ScheduleDefinition cadenceOf(
        final ScheduleDefinition declared, final TaskProperties task, final Duration initialDelay) {

        if (!task.hasCadence()) {

            return declaredWithInitialDelay(declared, initialDelay);
        }
        final String cron = task.cron();

        if (cron != null && !cron.isBlank()) {

            return ScheduleDefinition.cron(declared.name(), cron, zoneOf(declared, task), initialDelay);
        }
        return intervalCadence(declared.name(), task, initialDelay);
    }

    private static
        ScheduleDefinition intervalCadence(final String name, final TaskProperties task, final Duration initialDelay) {

        final Duration fixedRate = task.fixedRate();

        if (fixedRate != null) {

            return ScheduleDefinition.fixedRate(name, fixedRate, initialDelay);
        }
        final Duration fixedDelay = task.fixedDelay();

        if (fixedDelay == null) {

            throw new IllegalStateException("A configured cadence must carry a cron expression, a rate, or a delay.");
        }
        return ScheduleDefinition.fixedDelay(name, fixedDelay, initialDelay);
    }

    private static ZoneId zoneOf(final ScheduleDefinition declared, final TaskProperties task) {

        final String zone = task.zone();

        if (zone != null && !zone.isBlank()) {

            return ZoneId.of(zone);
        }
        final ZoneId declaredZone = declared.zone();

        if (declaredZone == null) {

            return ZoneId.systemDefault();
        }
        return declaredZone;
    }

    private static
        ScheduleDefinition declaredWithInitialDelay(final ScheduleDefinition declared, final Duration initialDelay) {

        if (initialDelay.equals(declared.initialDelay())) {

            return declared;
        }
        return new ScheduleDefinition(declared.name(), declared.kind(), declared.cron(), declared.zone(),
            declared.interval(), initialDelay, declared.overrunPolicy());
    }
}
