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
 * Completes a brokered provider sign-in without blocking — the reactive peer
 * of {@link FederatedBrokerHook}.
 *
 * <p>
 * The same contract as a publisher, for a WebFlux application whose session
 * service writes through a non-blocking store. <strong>Completing empty
 * refuses the redemption</strong>, exactly as returning {@code null} does from
 * the blocking hook. A WebFlux application that supplies only a blocking
 * {@link FederatedBrokerHook} still works: it is called on a scheduler meant
 * for blocking work, never on the event loop.
 * </p>
 *
 * <p>
 * The {@link LinkedAccount} is exactly what the linker emitted, so the
 * application's own account object is read with
 * {@link LinkedAccount#account(Class)} rather than fetched again.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * ReactiveFederatedBrokerHook brokerHook(SessionService sessions) {
 *
 *     return (
 *         linked,
 *         handoff) -> ReactorFlow.toFlow(Mono.justOrEmpty(linked.account(Account.class))
 *             .flatMap(sessions::open)
 *             .map(pair -> FederatedCredential.bearer(pair.access(), pair.lifetime())));
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FederatedBrokerHook
 * @see    LinkedAccount
 * @since  0.9.0
 */
@FunctionalInterface
public interface ReactiveFederatedBrokerHook {

    /**
     * Issues the credential for a redeemed sign-in, or refuses it.
     *
     * @param  account The account the linker resolved the identity to, with
     *                 the account object it attached, if any.
     * @param  handoff The redeemed sign-in.
     * @return         A publisher emitting the credential, or completing empty
     *                 to refuse.
     */
    Flow.Publisher<FederatedCredential> complete(LinkedAccount account, FederatedHandoff handoff);
}
