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

import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import okio.ByteString.Companion.encodeUtf8
import okio.ByteString.Companion.toByteString

/**
 * The client half of Proof Key for Code Exchange (RFC 7636), and the `state` that goes with it.
 *
 * Every provider sign-in makes a fresh verifier and sends only its SHA-256, so the one-time code the server hands back
 * is useless to whoever intercepts the redirect — another app registered for the same scheme, a process listening on
 * the same loopback port, a browser extension reading the URL. `S256` only: the `plain` method sends the verifier
 * itself and proves nothing.
 *
 * ```kotlin
 * val verifier = ProofKey.newVerifier()
 * val challenge = ProofKey.challengeOf(verifier) // sent now; the verifier is sent only to redeem
 * ```
 */
public object ProofKey {

    /** The only challenge method this client sends. */
    public const val S256: String = "S256"

    /**
     * How many random UUIDs one value is drawn from: 48 bytes, of which 366 bits are random — above the 256 bits RFC
     * 7636 §7.1 asks for — encoding to 64 characters, within its 43 to 128.
     */
    private const val UUIDS_PER_VALUE = 3

    /** Base64 padding, which neither a verifier nor a challenge may carry. */
    private const val PADDING = '='

    /**
     * A new verifier.
     *
     * @return an unguessable value of 64 unreserved characters.
     */
    public fun newVerifier(): String = encoded(randomBytes())

    /**
     * A new `state`.
     *
     * @return an unguessable value of 64 unreserved characters.
     */
    public fun newState(): String = encoded(randomBytes())

    /**
     * The `S256` challenge for a verifier: the base64url, unpadded SHA-256 of its ASCII bytes.
     *
     * @param verifier the verifier this attempt will present when it redeems its code.
     * @return the challenge to send when the attempt starts.
     */
    public fun challengeOf(verifier: String): String = verifier.encodeUtf8().sha256().base64Url().trimEnd(PADDING)

    // Uuid.random() is documented to draw from the platform's cryptographically secure generator on
    // every Kotlin target, which is exactly the property a verifier needs and the reason it is used
    // here rather than a per-platform `expect`. Kotlin's `Random` is predictable by design and must
    // never produce one. The opt-in is confined to this one call.
    @OptIn(ExperimentalUuidApi::class)
    private fun randomBytes(): ByteArray =
        (1..UUIDS_PER_VALUE).fold(ByteArray(0)) { bytes, _ -> bytes + Uuid.random().toByteArray() }

    private fun encoded(bytes: ByteArray): String = bytes.toByteString().base64Url().trimEnd(PADDING)
}
