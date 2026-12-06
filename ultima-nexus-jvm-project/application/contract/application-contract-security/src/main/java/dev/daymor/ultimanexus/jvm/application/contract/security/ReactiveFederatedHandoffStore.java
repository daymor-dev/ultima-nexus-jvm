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

import java.util.concurrent.Flow;

/**
 * Keeps provider sign-ins waiting to be redeemed, without blocking — the
 * reactive peer of {@link FederatedHandoffStore}.
 *
 * <p>
 * The same contract expressed as publishers, for a WebFlux application whose
 * hand-offs live in a non-blocking store (R2DBC, a reactive cache).
 * {@link #take(String)} must be atomic and removes the entry whatever the
 * redemption decides. A WebFlux application that supplies only a blocking
 * {@link FederatedHandoffStore} still works: it is called on a scheduler meant
 * for blocking work, never on the event loop.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * ReactiveFederatedHandoffStore handoffStore(DatabaseClient database) {
 *
 *     return new R2dbcFederatedHandoffStore(database); // DELETE ... RETURNING makes take() atomic
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FederatedHandoffStore
 * @since  0.9.0
 */
public interface ReactiveFederatedHandoffStore {

    /**
     * Keeps a hand-off until it is taken or expires.
     *
     * @param  codeHash The hash of the one-time code the client received.
     * @param  handoff  What the code redeems.
     * @return          A publisher emitting the kept hand-off once it is
     *                  stored.
     */
    Flow.Publisher<FederatedHandoff> save(String codeHash, FederatedHandoff handoff);

    /**
     * Removes and returns the hand-off a code redeems, atomically.
     *
     * @param  codeHash The hash of the presented code.
     * @return          A publisher emitting the hand-off, or completing empty
     *                  when none is kept under that hash.
     */
    Flow.Publisher<FederatedHandoff> take(String codeHash);
}
