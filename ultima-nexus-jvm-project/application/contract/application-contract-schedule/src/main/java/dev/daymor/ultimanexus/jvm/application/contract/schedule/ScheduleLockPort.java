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

import java.util.Optional;

/**
 * Grants at most one instance in a cluster the right to run a due schedule.
 *
 * <p>
 * On a single node a schedule fires once because only one scheduler holds it.
 * On several nodes every instance's clock reaches the same due moment, so
 * without coordination the task runs once <em>per instance</em>. This port is
 * the coordination seam: a backend answers "may I run this now?" against
 * storage all instances share, and the loser records
 * {@link ScheduleOutcome#NOT_OWNED} instead of doing the work twice.
 * </p>
 *
 * <p>
 * The contract is deliberately narrower than a general mutex. A lock is
 * acquired for a bounded lease rather than held until released, so an instance
 * that dies mid-run cannot wedge the schedule forever — the lease simply
 * expires. Implementations back this with the database, a cache, or any store
 * with an atomic conditional write; nothing here names one.
 * </p>
 *
 * {@snippet :
 * ScheduleLockPort lockPort = clusterLockPort();
 * Optional<ScheduleLock> lock = lockPort.acquire(definition);
 *
 * if (lock.isEmpty()) {
 *
 *     return ScheduleRun.passedOver(definition.name(), Instant.now(), ScheduleOutcome.NOT_OWNED);
 * }
 *
 * try (ScheduleLock held = lock.get()) {
 *
 *     runTheTask();
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ScheduleOutcome#NOT_OWNED
 * @see    ScheduleLock
 * @since  0.9.0
 */
@FunctionalInterface
public interface ScheduleLockPort {

    /**
     * Attempts to claim the right to run the given schedule now.
     *
     * <p>
     * Returns empty when another instance already holds the schedule, which is
     * the ordinary outcome on every node but one and never an error. A returned
     * lock must be closed by the caller once the run finishes so the next due
     * moment is not blocked for the whole lease.
     * </p>
     *
     * {@snippet :
     *
     * ScheduleDefinition nightly
     *     = ScheduleDefinition.cron("nightly-expiry", "0 0 2 * * *", ZoneId.of("UTC"), Duration.ZERO);
     *
     * Optional<ScheduleLock> lock = lockPort.acquire(nightly);
     *
     * boolean mine = lock.isPresent();
     * }
     *
     * @param  definition The schedule being claimed, never {@code null}.
     * @return            The held lock, or empty when another instance owns
     *                    this run.
     */
    Optional<ScheduleLock> acquire(ScheduleDefinition definition);
}
