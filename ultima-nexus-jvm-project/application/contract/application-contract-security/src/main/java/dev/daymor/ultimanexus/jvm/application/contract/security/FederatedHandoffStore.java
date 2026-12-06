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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import org.jspecify.annotations.Nullable;

/**
 * Keeps provider sign-ins waiting to be redeemed, keyed by a hash of their
 * one-time code.
 *
 * <p>
 * The framework ships an in-memory store, which is right for a single
 * instance. An application running several instances behind a load balancer
 * supplies its own — a table, a cache — because the redemption may reach a
 * different instance from the provider callback that issued the code.
 * </p>
 *
 * <p>
 * The store never sees a code, only its hash: a leaked store holds nothing
 * redeemable. {@link #take(String)} must be <strong>atomic</strong> — two
 * concurrent redemptions of one code must not both receive the hand-off — and
 * it removes the entry whatever the redemption then decides, which is what
 * makes a code single-use even when the verifier presented with it is wrong.
 * Expiry is checked by the framework; a store may also purge expired entries
 * on its own schedule.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * FederatedHandoffStore handoffStore(JdbcClient jdbc) {
 *
 *     return new JdbcFederatedHandoffStore(jdbc); // DELETE ... RETURNING makes take() atomic
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveFederatedHandoffStore
 * @see    FederatedHandoff
 * @since  0.9.0
 */
public interface FederatedHandoffStore {

    /**
     * Keeps a hand-off until it is taken or expires.
     *
     * @param codeHash The hash of the one-time code the client received.
     * @param handoff  What the code redeems.
     */
    void save(String codeHash, FederatedHandoff handoff);

    /**
     * Removes and returns the hand-off a code redeems, atomically.
     *
     * @param  codeHash The hash of the presented code.
     * @return          The hand-off, or {@code null} when none is kept under
     *                  that hash — never issued, already taken, or purged.
     */
    @Nullable
    FederatedHandoff take(String codeHash);
}
