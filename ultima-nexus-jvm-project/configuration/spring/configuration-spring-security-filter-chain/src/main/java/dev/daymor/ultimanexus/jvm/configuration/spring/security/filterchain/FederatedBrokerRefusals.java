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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Records, at debug level, why a brokered redemption was refused.
 *
 * <p>
 * The client is deliberately told only {@code invalid_grant}, whatever the
 * reason, so that the answer never reveals whether an account exists. That
 * makes a refusal undiagnosable from the client side; the reason is written
 * here instead, on the server, where only an operator reads it. Neither the
 * code nor the provider's subject is ever logged.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FederatedBrokerRefusals {

    /** The logger every refusal is recorded on. */
    private static final Logger LOGGER = LoggerFactory.getLogger(FederatedBrokerRefusals.class);

    private FederatedBrokerRefusals() {

        // Not instantiable
    }

    /**
     * A code that is not kept: never issued, already redeemed, or purged.
     *
     * @param clientId The client that presented it.
     */
    static void unknownCode(final String clientId) {

        LOGGER.debug("Federated code redemption by client '{}' refused: no such code is waiting "
            + "(never issued, already redeemed, or expired and purged).", clientId);
    }

    /**
     * A kept code the redemption does not match.
     *
     * @param clientId The client that presented it.
     * @param reason   Which check failed.
     */
    static void mismatch(final String clientId, final String reason) {

        LOGGER.debug("Federated code redemption by client '{}' refused: {}.", clientId, reason);
    }

    /**
     * An identity the account link refused.
     *
     * @param provider The provider that vouched for it.
     */
    static void unlinked(final String provider) {

        LOGGER.debug("Federated code redemption refused: the account link has no account for the identity "
            + "'{}' vouched for.", provider);
    }

    /**
     * A sign-in that came back from the provider but could not be handed off to
     * the client, which is told {@code server_error}.
     *
     * @param provider The provider the person signed in with.
     * @param failure  What went wrong.
     */
    static void handOffFailed(final String provider, final Throwable failure) {

        LOGGER.warn("A sign-in through '{}' returned from the provider but could not be handed off to the client; "
            + "the client is told server_error.", provider, failure);
    }

    /**
     * A redemption the application's hook refused.
     *
     * @param clientId The client that presented the code.
     */
    static void hookRefused(final String clientId) {

        LOGGER.debug("Federated code redemption by client '{}' refused by the application's broker hook.", clientId);
    }
}
