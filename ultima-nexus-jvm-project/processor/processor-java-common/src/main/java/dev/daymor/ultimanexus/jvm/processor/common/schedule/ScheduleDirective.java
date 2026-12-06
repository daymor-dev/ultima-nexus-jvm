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

import java.util.Objects;

/**
 * The neutral reading of one {@code @Schedule} declaration.
 *
 * <p>
 * Carries what the generator needs to emit the registration — the logical
 * name, the cadence, and the initial delay — with no scheduler type
 * anywhere. Exactly one cadence is set: a {@code cron} expression, a fixed
 * rate, or a fixed delay, matching the three shapes the neutral
 * {@code ScheduleDefinition} accepts.
 * </p>
 *
 * {@snippet :
 * ScheduleDirective directive = ScheduleDirectiveReader.read(mirror, "expireStale");
 *
 * if (directive.isCron()) {
 *
 *     // emit ScheduleDefinition.cron(...)
 * }
 * }
 *
 * @param  methodName   the annotated method the registration invokes.
 * @param  name         the logical schedule name; never empty — derived
 *                      from the method when the annotation leaves it blank.
 * @param  cron         the cron expression, or empty when the cadence is a
 *                      rate or a delay.
 * @param  fixedRate    the fixed period in milliseconds, or non-positive
 *                      when unset.
 * @param  fixedDelay   the fixed pause in milliseconds, or non-positive
 *                      when unset.
 * @param  initialDelay the delay before the first run, in milliseconds.
 * @param  zone         the time-zone id a cron expression is evaluated in,
 *                      or empty for the server's zone.
 * @author              Malcolm Rozé
 * @see                 ScheduleDirectiveReader
 * @since               0.9.0
 */
public record ScheduleDirective(
    String methodName, String name, String cron, long fixedRate, long fixedDelay, long initialDelay, String zone) {

    /**
     * Canonical constructor performing null-validation.
     *
     * @param methodName   the annotated method name.
     * @param name         the logical schedule name.
     * @param cron         the cron expression.
     * @param fixedRate    the fixed period in milliseconds.
     * @param fixedDelay   the fixed pause in milliseconds.
     * @param initialDelay the initial delay in milliseconds.
     * @param zone         the time-zone id.
     */
    public ScheduleDirective {

        Objects.requireNonNull(methodName, "methodName");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(cron, "cron");
        Objects.requireNonNull(zone, "zone");
    }

    /**
     * Returns whether the cadence is a cron expression.
     *
     * @return {@code true} when a cron expression is declared.
     */
    public boolean isCron() {

        return !cron.isEmpty();
    }

    /**
     * Returns whether the cadence is a fixed period between run starts.
     *
     * @return {@code true} when a positive fixed rate is declared.
     */
    public boolean isFixedRate() {

        return !isCron() && fixedRate > 0;
    }

    /**
     * Returns whether the cadence is a fixed pause between runs.
     *
     * @return {@code true} when a positive fixed delay is declared.
     */
    public boolean isFixedDelay() {

        return !isCron() && !isFixedRate() && fixedDelay > 0;
    }

    /**
     * Returns whether the declaration names a usable cadence at all.
     *
     * <p>
     * A declaration with no cron, rate, or delay is inert: the cadence is
     * expected to arrive from configuration under the schedule's name.
     * </p>
     *
     * @return {@code true} when a cadence is declared here.
     */
    public boolean hasCadence() {

        return isCron() || isFixedRate() || isFixedDelay();
    }
}
