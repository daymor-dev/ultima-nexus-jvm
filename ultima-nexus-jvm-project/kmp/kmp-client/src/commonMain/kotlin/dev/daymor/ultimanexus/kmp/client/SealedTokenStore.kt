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

import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.time.Instant
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Seals and opens a small secret, authenticating it against a context.
 *
 * Authenticated encryption: [open] either returns exactly what [seal] was given for the same `associatedData`, or
 * `null`. It never returns altered or foreign bytes.
 */
public interface KmpSealer {

    /**
     * Encrypts [plaintext], binding it to [associatedData]. Every call uses a fresh random nonce.
     *
     * @param plaintext the secret.
     * @param associatedData authenticated but not encrypted context, for example the store's name.
     * @return the sealed bytes, self-contained (nonce included).
     */
    public fun seal(plaintext: ByteArray, associatedData: ByteArray): ByteArray

    /**
     * Opens bytes produced by [seal].
     *
     * @param sealed the sealed bytes.
     * @param associatedData the context given to [seal].
     * @return the plaintext, or `null` when the bytes are corrupt, were sealed for another context, or the key is gone.
     */
    public fun open(sealed: ByteArray, associatedData: ByteArray): ByteArray?
}

/** Where sealed bytes live. A write replaces the previous content all at once or not at all. */
public interface KmpBlobStorage {

    /** @return the stored bytes, or `null` when nothing is stored. */
    public fun read(): ByteArray?

    /**
     * Replaces the stored bytes atomically: a reader sees the old content or the new, never a mixture.
     *
     * @param bytes the new content.
     */
    public fun write(bytes: ByteArray)

    /** Removes the stored bytes. */
    public fun delete()
}

/**
 * A [KmpTokenStore] that keeps the token sealed by a [KmpSealer] in a [KmpBlobStorage].
 *
 * The platform-neutral half of a silent persistent store: it owns the stored format and the failure policy, while the
 * platform supplies the key custody ([KmpSealer]) and the file ([KmpBlobStorage]). On Android, see
 * `AndroidSilentTokenStore`.
 * - The token is encoded as a one-byte format version followed by JSON, sealed with [name] as associated data, so a
 *   blob copied from another store (or another app's store name) does not open here.
 * - Anything unreadable (corrupt, tampered, key lost, unknown version, oversized) reads as `null`: the person signs in
 *   again. It never throws and never returns partial data. The unreadable blob is left in place until the next [write]
 *   or [clear] replaces it, so a transient key failure cannot destroy a session.
 * - Nothing here logs; [KmpToken.toString] hides the secrets.
 *
 * @property sealer key custody and encryption.
 * @property storage where the sealed bytes live.
 * @property name identifies this store; bound into every sealed blob.
 * @property context the context the blocking sealer and storage calls run on (the platform factory passes the IO
 *   dispatcher).
 */
public class SealedTokenStore(
    private val sealer: KmpSealer,
    private val storage: KmpBlobStorage,
    private val name: String,
    private val context: CoroutineContext = EmptyCoroutineContext,
) : KmpTokenStore {

    private val gate = Mutex()
    private val associatedData = (ASSOCIATED_PREFIX + name).encodeToByteArray()

    init {
        require(name.isNotBlank()) { "A token store needs a name" }
    }

    override suspend fun read(): KmpToken? =
        gate.withLock {
            withContext(context) {
                val sealed = storage.read()

                if (sealed == null || sealed.isEmpty() || sealed.size > MAX_SEALED_BYTES) {
                    return@withContext null
                }

                val plain = sealer.open(sealed, associatedData)

                if (plain == null || plain.isEmpty() || plain.size > MAX_PLAIN_BYTES || plain[0] != FORMAT_VERSION) {
                    return@withContext null
                }

                try {
                    val held = Json.decodeFromString<HeldToken>(plain.copyOfRange(1, plain.size).decodeToString())
                    KmpToken(
                        held.accessToken,
                        held.refreshToken,
                        held.expiresAtEpochSeconds?.let(Instant::fromEpochSeconds),
                    )
                } catch (_: IllegalArgumentException) {
                    // SerializationException is an IllegalArgumentException; so is an out-of-range instant.
                    null
                }
            }
        }

    override suspend fun write(token: KmpToken) {
        gate.withLock {
            withContext(context) {
                val json =
                    Json.encodeToString(HeldToken(token.accessToken, token.refreshToken, token.expiresAt?.epochSeconds))
                val plain = byteArrayOf(FORMAT_VERSION) + json.encodeToByteArray()

                storage.write(sealer.seal(plain, associatedData))
            }
        }
    }

    override suspend fun clear() {
        gate.withLock { withContext(context) { storage.delete() } }
    }

    @Serializable
    private data class HeldToken(
        val accessToken: String,
        val refreshToken: String? = null,
        val expiresAtEpochSeconds: Long? = null,
    ) {
        override fun toString(): String = "HeldToken[expiresAtEpochSeconds=$expiresAtEpochSeconds]"
    }

    private companion object {

        /** The stored format; a different value reads as no token. */
        private const val FORMAT_VERSION: Byte = 1

        /** Binds a blob to this scheme as well as to the store name. */
        private const val ASSOCIATED_PREFIX = "ultima-nexus.token-store.v1:"

        /** The largest sealed blob read; a token is a few KiB at most, so more is not ours. */
        private const val MAX_SEALED_BYTES = 256 * 1024

        /** The largest plaintext decoded. */
        private const val MAX_PLAIN_BYTES = 128 * 1024
    }
}
