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

package dev.daymor.ultimanexus.kmp.client

/**
 * Confirms the person holding the device before a stored credential is released.
 *
 * A fingerprint or a face is **not** a credential the server can verify: nothing about it travels, and the server could
 * not check it if it did. What it does is gate access to a token the device already holds — so this is a lock on
 * [KmpTokenStore], not a way of authenticating, and that is why it lives beside the credential port rather than in an
 * authentication feature.
 *
 * The strength of the gate is the platform's, not this contract's. A correct implementation binds a key in
 * hardware-backed storage to the biometric and decrypts the token with it, so a bypassed prompt yields nothing
 * readable; one that merely shows a prompt and then returns the token is defeated by patching out the check.
 * [BiometricTokenStore] arranges the calls; supplying a gate with that property is the implementation's responsibility.
 *
 * ```kotlin
 * val store = BiometricTokenStore(delegate = keystoreTokenStore(), gate = platformBiometricGate())
 * ```
 */
public interface KmpBiometricGate {

    /**
     * Whether this device can prompt at all.
     *
     * False on hardware with no sensor, and on a device where the user has enrolled nothing — both of which are
     * ordinary, so an application checks this rather than treating a failed prompt as an error.
     *
     * @return `true` when a prompt can be shown.
     */
    public suspend fun isAvailable(): Boolean

    /**
     * Prompts, and reports whether the person confirmed.
     *
     * Returning `false` covers every non-confirmation alike — cancelled, not recognised, no attempts left. They are not
     * distinguished because an application does the same thing for all of them: leave the token locked.
     *
     * @param reason shown to the person, saying what is being unlocked.
     * @return `true` when the person confirmed.
     */
    public suspend fun confirm(reason: String): Boolean
}

/**
 * A [KmpTokenStore] that releases its token only after a biometric confirmation.
 *
 * Reads are gated; writes and clears are not. Storing a token the application just obtained needs no confirmation — the
 * person demonstrably just signed in — and requiring one to *forget* a credential would make signing out harder than
 * signing in, which is the wrong way round for a safety action.
 *
 * When the device cannot prompt the delegate is read directly rather than refused. A phone with no enrolled fingerprint
 * is a normal phone, and locking the application out of its own stored token would make the feature a liability.
 * Applications wanting a hard requirement check [KmpBiometricGate.isAvailable] themselves and decline to enable it.
 *
 * @property delegate where the token is actually kept.
 * @property gate confirms the person before a read is answered.
 * @property reason shown on the prompt.
 */
public class BiometricTokenStore(
    private val delegate: KmpTokenStore,
    private val gate: KmpBiometricGate,
    private val reason: String = "Unlock your account",
) : KmpTokenStore {

    override suspend fun read(): KmpToken? {
        if (!gate.isAvailable()) {
            return delegate.read()
        }

        return if (gate.confirm(reason)) delegate.read() else null
    }

    override suspend fun write(token: KmpToken) {

        delegate.write(token)
    }

    override suspend fun clear() {

        delegate.clear()
    }
}
