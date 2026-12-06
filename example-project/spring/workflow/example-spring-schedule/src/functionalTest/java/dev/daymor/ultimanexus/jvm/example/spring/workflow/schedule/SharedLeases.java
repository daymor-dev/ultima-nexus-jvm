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

package dev.daymor.ultimanexus.jvm.example.spring.workflow.schedule;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleLock;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleLockPort;

/**
 * A cluster lock whose leases live in one place that every "instance" of a test shares, the way a database row
 * does for a real cluster.
 *
 * <p>
 * Claiming a schedule is an atomic conditional write, so exactly one claimant wins and the others are told the
 * schedule is taken. A test plays the other instance by taking a lease itself.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SharedLeases implements ScheduleLockPort {

    /** The schedules currently leased, by name. */
    private final Map<String, Boolean> leased = new ConcurrentHashMap<>();

    @Override
    public Optional<ScheduleLock> acquire(final ScheduleDefinition definition) {

        final String name = definition.name();

        if (leased.putIfAbsent(name, Boolean.TRUE) != null) {

            return Optional.empty();
        }
        return Optional.of(() -> leased.remove(name));
    }

    /**
     * Takes the lease of a schedule the way another instance of the cluster would.
     *
     * @param  name the schedule's name
     * @return      whether the lease was free.
     */
    boolean holdAsAnotherInstance(final String name) {

        return leased.putIfAbsent(name, Boolean.TRUE) == null;
    }

    /**
     * Releases a lease taken by {@link #holdAsAnotherInstance(String)}.
     *
     * @param name the schedule's name
     */
    void release(final String name) {

        leased.remove(name);
    }
}
