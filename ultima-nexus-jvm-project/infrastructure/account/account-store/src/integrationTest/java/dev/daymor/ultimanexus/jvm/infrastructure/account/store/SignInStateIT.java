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

package dev.daymor.ultimanexus.jvm.infrastructure.account.store;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import dev.daymor.ultimanexus.jvm.application.contract.account.SignInState;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Testcontainers integration test on a real PostgreSQL database: the failure counter and the session generation move
 * atomically under parallel callers, and a sign-in time belongs to its account.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SignInStateIT extends StoreItSupport {

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void everyParallelFailureCounts(final Stores stores) throws InterruptedException, ExecutionException {

        final UUID account = UUID.randomUUID();
        final List<Callable<Integer>> failures = new ArrayList<>();

        for (int racer = 0; racer < RACERS; racer++) {

            failures.add(() -> await(stores.states().incrementFailures(account)));
        }
        final Set<Integer> counts = new HashSet<>(inParallel(failures));

        assertThat(counts).hasSize(RACERS).contains(1, RACERS);
        assertThat(await(stores.states().current(account)).failedAttempts()).isEqualTo(RACERS);
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldLockClearAndAdvanceTheGeneration(final Stores stores) {

        final UUID account = UUID.randomUUID();
        final Instant until = Instant.now().plusSeconds(60);

        assertThat(await(stores.states().current(account))).isEqualTo(SignInState.initial(account));
        await(stores.states().incrementFailures(account));
        await(stores.states().lockUntil(account, until));
        assertThat(await(stores.states().current(account)).lockedUntil()).isCloseTo(until,
            within(1, ChronoUnit.SECONDS));

        await(stores.states().clearFailures(account));
        assertThat(await(stores.states().current(account)).failedAttempts()).isZero();
        assertThat(await(stores.states().current(account)).lockedUntil()).isNull();

        await(stores.states().incrementFailures(account));
        assertThat(await(stores.states().advanceVersion(account))).isEqualTo(1L);
        assertThat(await(stores.states().advanceVersion(account))).isEqualTo(2L);
        assertThat(await(stores.states().current(account)).failedAttempts()).isZero();
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void everyParallelGenerationMoveIsDistinct(final Stores stores) throws InterruptedException, ExecutionException {

        final UUID account = UUID.randomUUID();
        final List<Callable<Long>> moves = new ArrayList<>();

        for (int racer = 0; racer < RACERS; racer++) {

            moves.add(() -> await(stores.states().advanceVersion(account)));
        }

        assertThat(new HashSet<>(inParallel(moves))).hasSize(RACERS);
        assertThat(await(stores.states().current(account)).tokenVersion()).isEqualTo(RACERS);
    }

    @ParameterizedTest
    @MethodSource(StoreDatabase.STACK_SOURCE)
    void shouldKeepTheTimeOfSignInForItsOwnAccountOnly(final Stores stores) {

        final UUID family = UUID.randomUUID();
        final UUID account = UUID.randomUUID();
        final Instant first = Instant.parse("2026-01-01T00:00:00Z");
        final Instant later = first.plusSeconds(600);

        await(stores.sessions().begin(family, account, first));

        assertThat(await(stores.sessions().authenticatedAt(family))).isEqualTo(first);
        assertThat(await(stores.sessions().markAuthenticated(family, UUID.randomUUID(), later))).isFalse();
        assertThat(await(stores.sessions().markAuthenticated(family, account, later))).isTrue();
        assertThat(await(stores.sessions().authenticatedAt(family))).isEqualTo(later);
        assertThat(await(stores.sessions().authenticatedAt(UUID.randomUUID()))).isNull();
    }
}
