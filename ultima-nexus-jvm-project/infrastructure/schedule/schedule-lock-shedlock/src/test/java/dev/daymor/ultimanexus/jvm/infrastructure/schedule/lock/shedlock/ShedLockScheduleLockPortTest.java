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
import java.util.Optional;

import net.javacrumbs.shedlock.core.LockConfiguration;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.core.SimpleLock;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleLock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link ShedLockScheduleLockPort}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class ShedLockScheduleLockPortTest {

    /** The schedule name the port claims a lock under. */
    private static final String SCHEDULE_NAME = "nightly-expiry";

    /** The safety lease held past a run. */
    private static final Duration LEASE = Duration.ofMinutes(5);

    /** Mocked ShedLock provider. */
    @Mock
    private LockProvider lockProvider;

    /** Mocked lock the provider hands back on a successful claim. */
    @Mock
    private SimpleLock simpleLock;

    @Test
    void shouldReturnAdaptedLockWhenClaimSucceeds() {

        given(lockProvider.lock(any(LockConfiguration.class))).willReturn(Optional.of(simpleLock));

        final Optional<ScheduleLock> lock = port().acquire(definition());

        assertThat(lock).isPresent();
    }

    @Test
    void shouldReturnEmptyWhenAnotherInstanceOwnsTheClaim() {

        given(lockProvider.lock(any(LockConfiguration.class))).willReturn(Optional.empty());

        final Optional<ScheduleLock> lock = port().acquire(definition());

        assertThat(lock).isEmpty();
    }

    @Test
    void shouldUnlockThroughShedLockWhenTheAdaptedLockCloses() {

        given(lockProvider.lock(any(LockConfiguration.class))).willReturn(Optional.of(simpleLock));

        port().acquire(definition()).orElseThrow().close();

        then(simpleLock).should().unlock();
    }

    @Test
    void shouldClaimUnderTheScheduleNameAndConfiguredLeaseWhenAcquiring() {

        given(lockProvider.lock(any(LockConfiguration.class))).willReturn(Optional.empty());

        port().acquire(definition());

        final ArgumentCaptor<LockConfiguration> captor = ArgumentCaptor.forClass(LockConfiguration.class);
        then(lockProvider).should().lock(captor.capture());
        assertThat(captor.getValue().getName()).isEqualTo(SCHEDULE_NAME);
        assertThat(captor.getValue().getLockAtMostFor()).isEqualTo(LEASE);
    }

    private ShedLockScheduleLockPort port() {

        return new ShedLockScheduleLockPort(lockProvider, LEASE);
    }

    private static ScheduleDefinition definition() {

        return ScheduleDefinition.fixedRate(SCHEDULE_NAME, Duration.ofMinutes(1), Duration.ZERO);
    }
}
