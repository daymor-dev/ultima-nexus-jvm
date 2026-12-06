/*
 * Copyright (C) 2026 daymor.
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

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Flow;
import java.util.concurrent.locks.ReentrantLock;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.FederatedLinks;
import dev.daymor.ultimanexus.jvm.application.contract.account.LinkedProvider;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/** An in-memory store of federated links whose key is unique and whose removal is atomic, like the real ones. */
final class InMemoryFederatedLinks implements FederatedLinks {

    /** The account by the identity's key. */
    private final Map<String, UUID> accounts = new ConcurrentHashMap<>();

    /** The provider by the identity's key. */
    private final Map<String, String> providers = new ConcurrentHashMap<>();

    /** When each identity was linked, by its key. */
    private final Map<String, Instant> linkedAt = new ConcurrentHashMap<>();

    /** Makes a removal read the rows it deletes from. */
    private final ReentrantLock lock = new ReentrantLock();

    /** The directory, where the password of an account is read. */
    private final AccountDirectory directory;

    /** The clock the links are dated by. */
    private final Clock clock;

    InMemoryFederatedLinks(final AccountDirectory directory, final Clock clock) {

        this.directory = directory;
        this.clock = clock;
    }

    @Override
    public Flow.Publisher<UUID> findAccount(final String key) {

        return ReactorFlow.toFlow(Mono.defer(() -> Mono.justOrEmpty(accounts.get(key))));
    }

    @Override
    public Flow.Publisher<Boolean> link(final UUID accountId, final String provider, final String key) {

        return ReactorFlow.toFlow(Mono.fromSupplier(() -> {

            lock.lock();

            try {

                final boolean made = accounts.putIfAbsent(key, accountId) == null;

                if (made) {

                    providers.put(key, provider);
                    linkedAt.put(key, clock.instant());
                }
                return made;
            } finally {

                lock.unlock();
            }
        }));
    }

    @Override
    public Flow.Publisher<List<String>> providersOf(final UUID accountId) {

        return ReactorFlow
            .toFlow(Mono.fromSupplier(() -> keysOf(accountId).stream().map(providers::get).sorted().toList()));
    }

    @Override
    public Flow.Publisher<List<LinkedProvider>> detailsOf(final UUID accountId) {

        return ReactorFlow.toFlow(Mono.fromSupplier(() -> keysOf(accountId).stream()
            .map(key -> new LinkedProvider(providers.get(key), key, linkedAt.get(key)))
            .sorted(Comparator.comparing(LinkedProvider::linkedAt).thenComparing(LinkedProvider::key))
            .toList()));
    }

    @Override
    public Flow.Publisher<Boolean> unlink(final UUID accountId, final String provider) {

        return ReactorFlow.toFlow(Mono.fromSupplier(() -> removeUnlessLast(accountId, provider)));
    }

    @Override
    public Flow.Publisher<Void> deleteAllOf(final UUID accountId) {

        return ReactorFlow.toFlow(Mono.fromRunnable(() -> keysOf(accountId).forEach(this::forget)));
    }

    private boolean removeUnlessLast(final UUID accountId, final String provider) {

        lock.lock();

        try {

            final List<String> mine = keysOf(accountId);
            final List<String> there = mine.stream().filter(key -> providers.get(key).equals(provider)).toList();
            final Account holder = Publishers.await(directory.findById(accountId));
            final boolean password = holder != null && holder.hasPassword();

            if (there.isEmpty() || mine.size() == there.size() && !password) {

                return false;
            }
            there.forEach(this::forget);
            return true;
        } finally {

            lock.unlock();
        }
    }

    private List<String> keysOf(final UUID accountId) {

        return accounts.entrySet()
            .stream()
            .filter(entry -> entry.getValue().equals(accountId))
            .map(Map.Entry::getKey)
            .toList();
    }

    private void forget(final String key) {

        accounts.remove(key);
        providers.remove(key);
        linkedAt.remove(key);
    }
}
