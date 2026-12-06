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
import java.util.concurrent.atomic.AtomicBoolean;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.SignInSessions;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Sign-in sessions in memory.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class InMemorySignInSessions implements SignInSessions {

    /** The sign-ins by family. */
    private final Map<UUID, Entry> sessions = new ConcurrentHashMap<>();

    @Override
    public Flow.Publisher<Void> begin(final UUID familyId, final UUID accountId, final Instant at) {

        return ReactorFlow.toFlow(Mono.fromRunnable(() -> sessions.put(familyId, new Entry(accountId, at))));
    }

    @Override
    public Flow.Publisher<Instant> authenticatedAt(final UUID familyId) {

        return ReactorFlow.toFlow(Mono.fromSupplier(() -> {

            final Entry entry = sessions.get(familyId);

            if (entry == null) {

                return null;
            }
            return entry.at();
        }));
    }

    @Override
    public Flow.Publisher<Boolean> markAuthenticated(final UUID familyId, final UUID accountId, final Instant at) {

        return ReactorFlow.toFlow(Mono.fromSupplier(() -> {

            final AtomicBoolean updated = new AtomicBoolean();

            sessions.computeIfPresent(familyId, (key, entry) -> {

                if (!entry.accountId().equals(accountId)) {

                    return entry;
                }
                updated.set(true);
                return new Entry(accountId, at);
            });
            return updated.get();
        }));
    }

    @Override
    public Flow.Publisher<Void> deleteAllOf(final UUID accountId) {

        return ReactorFlow
            .toFlow(Mono.fromRunnable(() -> sessions.values().removeIf(entry -> entry.accountId().equals(accountId))));
    }

    /**
     * One sign-in.
     *
     * @param  accountId the account.
     * @param  at        when it last authenticated.
     * @author           Malcolm Rozé
     * @since            0.9.0
     */
    private record Entry(UUID accountId, Instant at) {}
}
