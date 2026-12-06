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

/**
 * The cadence a {@link ScheduleDefinition} fires on.
 *
 * <p>
 * The three kinds are mutually exclusive: a definition carries exactly one
 * of a cron expression, a fixed rate, or a fixed delay. The distinction
 * between {@link #FIXED_RATE} and {@link #FIXED_DELAY} matters whenever a
 * run can take longer than its interval — the former measures the period
 * from one start to the next, the latter from an end to the next start, so
 * only {@link #FIXED_DELAY} guarantees a gap between runs.
 * </p>
 *
 * {@snippet :
 *
 * if (definition.kind() == ScheduleKind.CRON) {
 *
 *     register(definition.cron(), definition.zone());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ScheduleDefinition
 * @since  0.9.0
 */
public enum ScheduleKind {

    /** Fires on the instants matched by a cron expression, evaluated in the definition's zone. */
    CRON,

    /** Fires at a fixed period measured from the start of one run to the start of the next. */
    FIXED_RATE,

    /** Fires at a fixed pause measured from the end of one run to the start of the next. */
    FIXED_DELAY
}
