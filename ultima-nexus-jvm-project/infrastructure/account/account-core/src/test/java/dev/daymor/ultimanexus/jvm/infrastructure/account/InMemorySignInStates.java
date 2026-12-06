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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Flow;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.SignInState;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInStates;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Sign-in states in memory, moved by atomic map operations as the real stores move them by one statement.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class InMemorySignInStates implements SignInStates {

    /** The states by account. */
    private final Map<UUID, SignInState> states = new ConcurrentHashMap<>();

    int size() {

        return states.size();
    }

    @Override
    public Flow.Publisher<SignInState> current(final UUID accountId) {

        return ReactorFlow
            .toFlow(Mono.fromSupplier(() -> states.getOrDefault(accountId, SignInState.initial(accountId))));
    }

    @Override
    public Flow.Publisher<Integer> incrementFailures(final UUID accountId) {

        return ReactorFlow.toFlow(Mono.fromSupplier(() -> states.merge(accountId,
            new SignInState(accountId, 1, null, 0L),
            (old, added) -> new SignInState(accountId, old.failedAttempts() + 1, old.lockedUntil(), old.tokenVersion()))
            .failedAttempts()));
    }

    @Override
    public Flow.Publisher<Void> lockUntil(final UUID accountId, final Instant until) {

        return ReactorFlow.toFlow(Mono.fromRunnable(() -> states.computeIfPresent(accountId,
            (key, old) -> new SignInState(accountId, old.failedAttempts(), until, old.tokenVersion()))));
    }

    @Override
    public Flow.Publisher<Void> clearFailures(final UUID accountId) {

        return ReactorFlow.toFlow(Mono.fromRunnable(() -> states.computeIfPresent(accountId,
            (key, old) -> new SignInState(accountId, 0, null, old.tokenVersion()))));
    }

    @Override
    public Flow.Publisher<Long> advanceVersion(final UUID accountId) {

        return ReactorFlow.toFlow(Mono.fromSupplier(
            () -> states
                .merge(accountId, new SignInState(accountId, 0, null, 1L),
                    (old, added) -> new SignInState(accountId, 0, null, old.tokenVersion() + 1))
                .tokenVersion()));
    }

    @Override
    public Flow.Publisher<Void> deleteOf(final UUID accountId) {

        return ReactorFlow.toFlow(Mono.fromRunnable(() -> states.remove(accountId)));
    }
}
