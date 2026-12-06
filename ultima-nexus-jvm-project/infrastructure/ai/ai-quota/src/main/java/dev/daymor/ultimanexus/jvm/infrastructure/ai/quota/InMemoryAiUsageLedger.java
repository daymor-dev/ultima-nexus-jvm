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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.quota;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

/**
 * A ledger in memory: counters live as long as the process.
 *
 * <p>
 * For tests and single-instance applications that accept a restart forgetting
 * the day's count. A restart then lets the application spend the provider's
 * quota twice, so a production application uses a persistent ledger.
 * </p>
 *
 * {@snippet :
 *
 * AiUsageLedger ledger = new InMemoryAiUsageLedger();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class InMemoryAiUsageLedger implements AiUsageLedger {

    /** The counters by model and day. */
    private final Map<Key, Usage> rows = new ConcurrentHashMap<>();

    @Override
    public Mono<Boolean> reserve(
        final String model, final LocalDate day, final AiKind kind, final int tokens, final int requestCap,
        final long tokenCap, final Instant now) {

        return Mono.fromSupplier(() -> {

            final AtomicBoolean counted = new AtomicBoolean();

            rows.compute(new Key(model, day), (key, current) -> {

                final Usage usage = orNone(current);

                if (!fits(usage, kind, tokens, requestCap, tokenCap, now)) {

                    return usage;
                }

                counted.set(true);

                return plusOne(usage, kind, tokens);
            });

            return counted.get();
        });
    }

    @Override
    public Mono<Void> adjustTokens(final String model, final LocalDate day, final long delta) {

        return Mono
            .fromRunnable(() -> rows.computeIfPresent(new Key(model, day), (key, usage) -> new Usage(usage.requests(),
                usage.embedRequests(), Math.max(0L, usage.tokensEst() + delta), usage.blockedUntil())));
    }

    private static boolean fits(
        final Usage usage, final AiKind kind, final int tokens, final int requestCap, final long tokenCap,
        final Instant now) {

        if (usage.blockedUntil() != null && usage.blockedUntil().isAfter(now)) {

            return false;
        }

        if (kind == AiKind.EMBEDDING) {

            return usage.embedRequests() < requestCap;
        }

        return usage.requests() < requestCap && usage.tokensEst() + tokens <= tokenCap;
    }

    private static Usage plusOne(final Usage usage, final AiKind kind, final int tokens) {

        if (kind == AiKind.EMBEDDING) {

            return new Usage(usage.requests(), usage.embedRequests() + 1, usage.tokensEst(), usage.blockedUntil());
        }

        return new Usage(usage.requests() + 1, usage.embedRequests(), usage.tokensEst() + tokens, usage.blockedUntil());
    }

    @Override
    public Mono<Usage> usage(final String model, final LocalDate day) {

        return Mono.fromSupplier(() -> orNone(rows.get(new Key(model, day))));
    }

    @Override
    public Mono<Void> blockUntil(final String model, final LocalDate day, final Instant until) {

        return Mono.fromRunnable(() -> rows.compute(new Key(model, day), (key, current) -> {

            final Usage usage = orNone(current);
            Instant longest = until;

            if (usage.blockedUntil() != null && usage.blockedUntil().isAfter(until)) {

                longest = usage.blockedUntil();
            }

            return new Usage(usage.requests(), usage.embedRequests(), usage.tokensEst(), longest);
        }));
    }

    private static Usage orNone(final @Nullable Usage current) {

        if (current == null) {

            return Usage.NONE;
        }

        return current;
    }

    private record Key(String model, LocalDate day) {}
}
