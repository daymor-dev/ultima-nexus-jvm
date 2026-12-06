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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.quota;

import java.time.Instant;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.AiKind;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.AiUsageLedger;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.InMemoryAiUsageLedger;

/** An in-memory ledger that counts the admissions it grants and the settlements it records. */
final class CountingLedger implements AiUsageLedger {

    /** The admitted requests. */
    final AtomicInteger admissions = new AtomicInteger();

    /** The tokens the ledger holds: what was reserved plus every settlement. */
    final AtomicLong held = new AtomicLong();

    /** The token settlements. */
    final AtomicInteger settlements = new AtomicInteger();

    /** The counters. */
    private final AiUsageLedger delegate = new InMemoryAiUsageLedger();

    @Override
    public Mono<Boolean> reserve(
        final String model, final LocalDate day, final AiKind kind, final int tokens, final int requestCap,
        final long tokenCap, final Instant now) {

        return delegate.reserve(model, day, kind, tokens, requestCap, tokenCap, now).doOnNext(admitted -> {

            if (admitted) {

                admissions.incrementAndGet();
                held.addAndGet(tokens);
            }
        });
    }

    @Override
    public Mono<Usage> usage(final String model, final LocalDate day) {

        return delegate.usage(model, day);
    }

    @Override
    public Mono<Void> blockUntil(final String model, final LocalDate day, final Instant until) {

        return delegate.blockUntil(model, day, until);
    }

    @Override
    public Mono<Void> adjustTokens(final String model, final LocalDate day, final long delta) {

        settlements.incrementAndGet();
        held.addAndGet(delta);

        return delegate.adjustTokens(model, day, delta);
    }
}
