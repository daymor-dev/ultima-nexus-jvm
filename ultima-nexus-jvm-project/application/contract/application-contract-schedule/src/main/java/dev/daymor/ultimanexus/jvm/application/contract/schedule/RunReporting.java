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
 * A value a scheduled task produces that says what the run did.
 *
 * <p>
 * A scheduled run is about its effect, so by default nothing it returns is kept. A task that has counts worth
 * showing an operator (rows examined, queued, skipped, deleted) returns, or for a publisher emits, a value that
 * implements this interface; the backend turns it into the {@link ScheduleRunDetail} recorded with the run. A
 * publisher that emits several (one per tenant) has them merged with {@link ScheduleRunDetail#merge}. A task whose
 * values do not implement it reports nothing, exactly as before.
 * </p>
 *
 * {@snippet :
 *
 * record Purged(long rows) implements RunReporting {
 *
 *     public ScheduleRunDetail runDetail() {
 *
 *         return ScheduleRunDetail.of(
 *             rows == 0 ? ScheduleRunDetail.Reason.NOTHING_PENDING : ScheduleRunDetail.Reason.COMPLETED,
 *             Map.of("deleted", rows));
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ScheduledTaskPort#registerReporting(ScheduleDefinition, java.util.function.Supplier)
 * @since  0.9.0
 */
@FunctionalInterface
public interface RunReporting {

    /**
     * Describes what the run did.
     *
     * @return the detail kept with the run.
     */
    ScheduleRunDetail runDetail();
}
