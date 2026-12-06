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
 * What removing a provider from a signed-in account came to.
 *
 * <p>
 * Each value is answered with its own status, so a client can tell a person
 * that the provider was never attached apart from one whose last way in was
 * kept on purpose.
 * </p>
 *
 * {@snippet :
 *
 * return others.isEmpty() && !account.hasPassword()
 *     ? FederatedDisconnectOutcome.REFUSED : FederatedDisconnectOutcome.DISCONNECTED;
 * }
 *
 * @author Malcolm Rozé
 * @see    FederatedConnector
 * @see    ReactiveFederatedConnector
 * @since  0.9.0
 */
public enum FederatedDisconnectOutcome {

    /** The provider no longer opens the account ({@code 204}). */
    DISCONNECTED,

    /** The account has no identity at that provider ({@code 404}). */
    NOT_CONNECTED,

    /**
     * The application kept it — typically because it is the account's only
     * way to sign in ({@code 409}).
     */
    REFUSED
}
