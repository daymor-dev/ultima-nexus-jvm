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

package dev.daymor.ultimanexus.kmp.frontend

import dev.daymor.ultimanexus.kmp.client.KmpToken
import dev.daymor.ultimanexus.kmp.client.KmpTokenStore

/**
 * Takes over the credential a redeemed provider sign-in received, and says whether the sign-in stands.
 *
 * The server has already accepted the person when this runs, but the sign-in is not over until the app holds the
 * session. Keeping it can still fail — the device cannot persist the refresh token, the response lacks one the app's
 * sessions need, the app declines the account it opened — and a sign-in that reported [FederatedSignInResult.Succeeded]
 * anyway would leave a screen moving into an app that has no session. So whatever this returns is the sign-in's
 * outcome: [FederatedSignInResult.Succeeded] once the credential is kept, [FederatedSignInResult.Failed] with the
 * reason when it cannot be.
 *
 * [storingIn] is the common case: the credential is written to the store a generated client's `StoredTokenCredentials`
 * reads, so every generated client is signed in from the next call on.
 *
 * ```kotlin
 * val adoption = FederatedTokenAdoption { token ->
 *     val refresh = token.refreshToken
 *     if (refresh == null || !session.open(token.accessToken, refresh)) {
 *         FederatedSignInResult.Failed(FederatedFailureKind.UNKNOWN, "the session could not be kept")
 *     } else {
 *         FederatedSignInResult.Succeeded
 *     }
 * }
 * ```
 *
 * @see BrokerFederatedSignIn
 */
public fun interface FederatedTokenAdoption {

    /**
     * Keeps the credential the server issued, or refuses it.
     *
     * @param token the credential the redemption received, its expiry measured from now.
     * @return the sign-in's outcome: [FederatedSignInResult.Succeeded] once the credential is kept, or
     *   [FederatedSignInResult.Failed] saying why it could not be.
     */
    public suspend fun adopt(token: KmpToken): FederatedSignInResult

    public companion object {

        /**
         * Keeps every credential in [store], which cannot refuse one.
         *
         * ```kotlin
         * val adoption = FederatedTokenAdoption.storingIn(InMemoryTokenStore())
         * ```
         *
         * @param store where the credential is kept.
         * @return the adoption writing to [store] and reporting the sign-in succeeded.
         */
        public fun storingIn(store: KmpTokenStore): FederatedTokenAdoption = FederatedTokenAdoption { token ->
            store.write(token)
            FederatedSignInResult.Succeeded
        }
    }
}
