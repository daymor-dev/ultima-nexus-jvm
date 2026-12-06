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

package dev.daymor.ultimanexus.jvm.infrastructure.schedule.lock.shedlock;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

import net.javacrumbs.shedlock.core.ClockProvider;
import net.javacrumbs.shedlock.core.LockConfiguration;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.core.SimpleLock;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleLock;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleLockPort;

/**
 * Backs the vendor-neutral {@link ScheduleLockPort} with ShedLock.
 *
 * <p>
 * A due schedule claims a named lock through a shared {@link LockProvider},
 * so exactly one instance in the cluster runs the task and every other
 * instance sees an empty result — the ordinary outcome, not an error. The
 * store behind the provider (a database table, a cache key, whatever the
 * application already runs) never surfaces here: this adapter speaks only
 * ShedLock's provider interface, so switching stores is a wiring change and
 * never a code change.
 * </p>
 *
 * <p>
 * The lease is bounded rather than held to completion. An instance that
 * dies mid-run cannot wedge the schedule forever — once {@code lockAtMostFor}
 * elapses the lock is free again. The lease is a configuration of this
 * adapter, not of the neutral {@link ScheduleDefinition}, because how long a
 * safety lease should outlast a run is a property of the deployment, not of
 * the cadence.
 * </p>
 *
 * {@snippet :
 *
 * LockProvider provider = new JdbcTemplateLockProvider(dataSource);
 *
 * ScheduleLockPort lockPort = new ShedLockScheduleLockPort(provider, Duration.ofMinutes(10));
 *
 * Optional<ScheduleLock> held = lockPort.acquire(nightly);
 * }
 *
 * @author Malcolm Rozé
 * @see    ScheduleLockPort
 * @see    LockProvider
 * @since  0.9.0
 */
public final class ShedLockScheduleLockPort implements ScheduleLockPort {

    /** The default safety lease held past a run when none is configured. */
    private static final Duration DEFAULT_LOCK_AT_MOST_FOR = Duration.ofMinutes(10);

    /** The ShedLock provider backing every claim. */
    private final LockProvider lockProvider;

    /** The maximum time a claim is held before its lease expires. */
    private final Duration lockAtMostFor;

    /**
     * Creates a port holding a claim for the default safety lease.
     *
     * {@snippet :
     *
     * ScheduleLockPort lockPort = new ShedLockScheduleLockPort(lockProvider);
     * }
     *
     * @param provider The ShedLock provider backing every claim.
     */
    public ShedLockScheduleLockPort(final LockProvider provider) {

        this(provider, DEFAULT_LOCK_AT_MOST_FOR);
    }

    /**
     * Creates a port holding a claim for the given safety lease.
     *
     * {@snippet :
     *
     * ScheduleLockPort lockPort = new ShedLockScheduleLockPort(lockProvider, Duration.ofMinutes(5));
     * }
     *
     * @param provider   The ShedLock provider backing every claim.
     * @param maxLockFor The maximum time a claim is held before its lease
     *                   expires, sized to comfortably outlast the longest
     *                   run so a healthy instance is never pre-empted.
     */
    public ShedLockScheduleLockPort(final LockProvider provider, final Duration maxLockFor) {

        this.lockProvider = Objects.requireNonNull(provider, "provider");
        this.lockAtMostFor = Objects.requireNonNull(maxLockFor, "maxLockFor");
    }

    @Override
    public Optional<ScheduleLock> acquire(final ScheduleDefinition definition) {

        Objects.requireNonNull(definition, "definition");
        final LockConfiguration configuration
            = new LockConfiguration(now(), definition.name(), lockAtMostFor, Duration.ZERO);
        return lockProvider.lock(configuration).map(ShedLockScheduleLockPort::adapt);
    }

    private static Instant now() {

        return ClockProvider.now();
    }

    private static ScheduleLock adapt(final SimpleLock lock) {

        return lock::unlock;
    }
}
