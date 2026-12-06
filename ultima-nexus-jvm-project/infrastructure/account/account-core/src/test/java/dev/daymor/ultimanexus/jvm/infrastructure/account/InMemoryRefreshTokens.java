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
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.RefreshTokens;
import dev.daymor.ultimanexus.jvm.application.contract.account.StoredRefreshToken;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Refresh tokens in memory, with the atomic claim the real stores do in one conditional update.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class InMemoryRefreshTokens implements RefreshTokens {

    /** The tokens by the hash of their secret. */
    private final Map<String, StoredRefreshToken> tokens = new ConcurrentHashMap<>();

    List<StoredRefreshToken> all() {

        return List.copyOf(tokens.values());
    }

    StoredRefreshToken byHash(final String hash) {

        return Objects.requireNonNull(tokens.get(hash));
    }

    @Override
    public Flow.Publisher<Void> save(final StoredRefreshToken token) {

        return ReactorFlow.toFlow(Mono.fromRunnable(() -> tokens.put(token.tokenHash(), token)));
    }

    @Override
    public Flow.Publisher<StoredRefreshToken> findByHash(final String tokenHash) {

        return ReactorFlow.toFlow(Mono.justOrEmpty(tokens.get(tokenHash)));
    }

    @Override
    public Flow.Publisher<Boolean> claim(final String tokenHash, final Instant now) {

        return ReactorFlow.toFlow(Mono.fromSupplier(() -> {

            final AtomicBoolean claimed = new AtomicBoolean();

            tokens.computeIfPresent(tokenHash, (key, token) -> {

                if (token.rotatedAt() != null || token.revoked()) {

                    return token;
                }
                claimed.set(true);
                return new StoredRefreshToken(token.accountId(), token.familyId(), token.tokenHash(), token.expiresAt(),
                    token.familyExpiresAt(), now, false);
            });
            return claimed.get();
        }));
    }

    @Override
    public Flow.Publisher<Void> revokeFamily(final UUID familyId) {

        return ReactorFlow.toFlow(Mono.fromRunnable(() -> revokeWhere(token -> token.familyId().equals(familyId))));
    }

    @Override
    public Flow.Publisher<Void> revokeAllOf(final UUID accountId) {

        return ReactorFlow.toFlow(Mono.fromRunnable(() -> revokeWhere(token -> token.accountId().equals(accountId))));
    }

    @Override
    public Flow.Publisher<Void> deleteAllOf(final UUID accountId) {

        return ReactorFlow
            .toFlow(Mono.fromRunnable(() -> tokens.values().removeIf(token -> token.accountId().equals(accountId))));
    }

    private void revokeWhere(final Predicate<StoredRefreshToken> selected) {

        tokens.replaceAll((id, token) -> {

            if (!selected.test(token)) {

                return token;
            }
            return new StoredRefreshToken(token.accountId(), token.familyId(), token.tokenHash(), token.expiresAt(),
                token.familyExpiresAt(), token.rotatedAt(), true);
        });
    }
}
