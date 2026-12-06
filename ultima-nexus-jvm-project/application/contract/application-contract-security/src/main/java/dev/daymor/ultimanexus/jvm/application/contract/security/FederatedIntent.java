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
 * What an installed client started a brokered provider sign-in for.
 *
 * <p>
 * Recorded when the client starts the round trip and checked again when it
 * redeems the resulting code, so a code issued to attach a provider to a
 * signed-in account can never be spent to sign in, and the reverse. Without
 * that binding, a code intercepted from a "connect" round trip would open the
 * account it was meant to extend.
 * </p>
 *
 * {@snippet :
 *
 * if (handoff.intent() == FederatedIntent.CONNECT) {
 *
 *     // Redeemed only at the connect endpoint, by a caller already signed in.
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FederatedHandoff
 * @since  0.9.0
 */
public enum FederatedIntent {

    /** Sign in: the redeemed code is exchanged for the application's own credential. */
    SIGN_IN,

    /** Connect: the provider identity is attached to the account already signed in. */
    CONNECT
}
