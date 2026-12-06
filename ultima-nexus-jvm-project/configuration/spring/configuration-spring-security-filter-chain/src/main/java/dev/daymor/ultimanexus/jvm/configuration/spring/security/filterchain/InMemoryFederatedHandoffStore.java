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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoff;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoffStore;

/**
 * Keeps brokered sign-ins in this instance's memory — the default store.
 *
 * <p>
 * Right for a single instance: a code is redeemed within a minute of being
 * issued, so nothing worth surviving a restart is lost with it. An
 * application running several instances supplies a shared
 * {@link FederatedHandoffStore} instead, because the redemption may reach an
 * instance other than the one that served the provider callback.
 * </p>
 *
 * <p>
 * Bounded, so a flood of started-and-abandoned sign-ins cannot exhaust
 * memory: expired entries are dropped whenever one is saved, and once the
 * bound is reached a new sign-in is refused until older ones expire.
 * </p>
 *
 * {@snippet :
 *
 * FederatedHandoffStore store = new InMemoryFederatedHandoffStore(Clock.systemUTC(), 10_000);
 * }
 *
 * @author Malcolm Rozé
 * @see    FederatedHandoffStore
 * @since  0.9.0
 */
public final class InMemoryFederatedHandoffStore implements FederatedHandoffStore {

    /** The bound applied by the framework's default bean. */
    public static final int DEFAULT_CAPACITY = 10_000;

    /** The hand-offs, keyed by code hash. */
    private final Map<String, FederatedHandoff> handoffs = new ConcurrentHashMap<>();

    /** The clock expiry is measured against. */
    private final Clock clock;

    /** How many hand-offs may wait at once. */
    private final int capacity;

    /**
     * Creates an empty store.
     *
     * @param clock    The clock expiry is measured against.
     * @param capacity How many hand-offs may wait at once.
     */
    public InMemoryFederatedHandoffStore(final Clock clock, final int capacity) {

        this.clock = clock;
        this.capacity = capacity;
    }

    /**
     * Keeps a hand-off, dropping expired ones first.
     *
     * {@snippet :
     *
     * store.save(codeHash, handoff);
     * }
     *
     * @param  codeHash              The hash of the one-time code.
     * @param  handoff               What the code redeems.
     * @throws IllegalStateException When the bound is reached, so the
     *                               sign-in is refused rather than memory
     *                               exhausted.
     */
    @Override
    public void save(final String codeHash, final FederatedHandoff handoff) {

        handoffs.values().removeIf(kept -> kept.isExpiredAt(clock.instant()));

        if (handoffs.size() >= capacity) {

            throw new IllegalStateException(
                "Too many federated sign-ins are waiting to be redeemed; this one is refused until older ones expire.");
        }
        handoffs.put(codeHash, handoff);
    }

    /**
     * Removes and returns a hand-off; atomic, since the map's removal is.
     *
     * {@snippet :
     *
     * FederatedHandoff handoff = store.take(codeHash); // null the second time
     * }
     *
     * @param  codeHash The hash of the presented code.
     * @return          The hand-off, or {@code null} when none is kept.
     */
    @Override
    public @Nullable FederatedHandoff take(final String codeHash) {

        return handoffs.remove(codeHash);
    }
}
