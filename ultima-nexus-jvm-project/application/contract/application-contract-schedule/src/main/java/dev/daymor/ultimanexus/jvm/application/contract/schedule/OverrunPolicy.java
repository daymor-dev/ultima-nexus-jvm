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
 * What a backend does when a run comes due while the previous one is still
 * going.
 *
 * <p>
 * The choice is explicit rather than inherited from the thread pool. A
 * scheduler backed by virtual threads runs every due task on its own thread,
 * so a task that regularly outlives its interval would pile up runs without
 * the guard {@link #SKIP} provides. Declaring the policy keeps the behaviour
 * the same whether the application runs on a pooled or a virtual-thread
 * scheduler.
 * </p>
 *
 * {@snippet :
 *
 * ScheduleDefinition hourly = ScheduleDefinition.fixedRate("rebuild", Duration.ofHours(1), Duration.ZERO)
 *     .withOverrunPolicy(OverrunPolicy.SKIP);
 * }
 *
 * @author Malcolm Rozé
 * @see    ScheduleDefinition#overrunPolicy()
 * @since  0.9.0
 */
public enum OverrunPolicy {

    /**
     * Drops the due run when the previous one is still going, and records it
     * as {@link ScheduleOutcome#SKIPPED}. The cadence is preserved: the run
     * after it fires at its normal time.
     */
    SKIP,

    /**
     * Starts the due run regardless, so two runs of the same schedule can
     * overlap. Appropriate only for a task that is safe to run concurrently
     * with itself.
     */
    CONCURRENT
}
