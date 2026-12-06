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

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicBoolean;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimeTokens;
import dev.daymor.ultimanexus.jvm.application.contract.account.StoredOneTimeToken;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/** An in-memory store of one-time codes whose claim is atomic, like the real ones. */
final class InMemoryOneTimeTokens implements OneTimeTokens {

    /** The stored codes by the hash of their secret. */
    private final Map<String, StoredOneTimeToken> tokens = new ConcurrentHashMap<>();

    List<StoredOneTimeToken> all() {

        return List.copyOf(tokens.values());
    }

    @Override
    public Flow.Publisher<Void> save(final StoredOneTimeToken token) {

        return ReactorFlow.toFlow(Mono.fromRunnable(() -> tokens.put(token.tokenHash(), token)));
    }

    @Override
    public Flow.Publisher<StoredOneTimeToken> findByHash(final String tokenHash) {

        return ReactorFlow.toFlow(Mono.justOrEmpty(tokens.get(tokenHash)));
    }

    @Override
    public Flow.Publisher<StoredOneTimeToken> findOpen(final UUID accountId, final String purpose, final Instant now) {

        return ReactorFlow.toFlow(Mono.defer(() -> Mono.justOrEmpty(tokens.values()
            .stream()
            .filter(token -> token.accountId().equals(accountId) && token.isRedeemableFor(purpose, now))
            .max(Comparator.comparing(StoredOneTimeToken::createdAt)))));
    }

    @Override
    public Flow.Publisher<Boolean> claim(final String tokenHash, final String purpose, final Instant now) {

        return ReactorFlow.toFlow(Mono.fromSupplier(() -> {

            final AtomicBoolean claimed = new AtomicBoolean();

            tokens.computeIfPresent(tokenHash, (key, token) -> {

                if (!token.isRedeemableFor(purpose, now)) {

                    return token;
                }
                claimed.set(true);
                return consumed(token, now);
            });
            return claimed.get();
        }));
    }

    @Override
    public Flow.Publisher<Void> supersede(final UUID accountId, final String purpose, final Instant now) {

        return ReactorFlow.toFlow(Mono.fromRunnable(() -> tokens.replaceAll((hash, token) -> {

            if (token.accountId().equals(accountId) && token.purpose().equals(purpose) && token.consumedAt() == null) {

                return consumed(token, now);
            }
            return token;
        })));
    }

    @Override
    public Flow.Publisher<Instant> latestIssuedAt(final UUID accountId, final String purpose) {

        return ReactorFlow.toFlow(Mono.defer(() -> Mono.justOrEmpty(tokens.values()
            .stream()
            .filter(token -> token.accountId().equals(accountId) && token.purpose().equals(purpose))
            .map(StoredOneTimeToken::createdAt)
            .max(Instant::compareTo))));
    }

    @Override
    public Flow.Publisher<Void> deleteAllOf(final UUID accountId) {

        return ReactorFlow
            .toFlow(Mono.fromRunnable(() -> tokens.values().removeIf(token -> token.accountId().equals(accountId))));
    }

    private static StoredOneTimeToken consumed(final StoredOneTimeToken token, final Instant now) {

        return new StoredOneTimeToken(token.accountId(), token.purpose(), token.tokenHash(), token.expiresAt(), now,
            token.email(), token.createdAt());
    }
}
