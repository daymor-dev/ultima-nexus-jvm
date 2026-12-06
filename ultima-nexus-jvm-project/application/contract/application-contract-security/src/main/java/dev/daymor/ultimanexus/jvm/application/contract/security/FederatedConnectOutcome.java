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

/**
 * What attaching a provider identity to a signed-in account came to.
 *
 * <p>
 * Each value is answered with its own status, so a client can tell a person
 * whose provider account already opens another account apart from one whose
 * attempt was simply refused.
 * </p>
 *
 * {@snippet :
 *
 * return links.exists(identity.key()) ? FederatedConnectOutcome.TAKEN : FederatedConnectOutcome.CONNECTED;
 * }
 *
 * @author Malcolm Rozé
 * @see    FederatedConnector
 * @since  0.9.0
 */
public enum FederatedConnectOutcome {

    /** The identity now opens the signed-in account ({@code 204}). */
    CONNECTED,

    /**
     * The identity already opens another account, or the account already has
     * one at that provider ({@code 409}).
     */
    TAKEN,

    /** The application declined, for a reason it does not give ({@code 400}). */
    REFUSED
}
