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

import java.io.File
import java.nio.file.Files
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

/** Proves the silent token store's format, failure policy and storage on the JVM, with a software AES key. */
class SealedTokenStoreTest {

    /** A software key standing in for the Keystore; `lose()` models a key the device dropped. */
    private class SoftKeys : KmpSealingKeys {

        private var key: SecretKey? = null

        override fun obtain(): SecretKey =
            key ?: KeyGenerator.getInstance("AES").apply { init(256) }.generateKey().also { key = it }

        override fun existing(): SecretKey? = key

        fun lose() {
            key = null
        }
    }

    private class MemoryBlob : KmpBlobStorage {

        var bytes: ByteArray? = null

        override fun read(): ByteArray? = bytes

        override fun write(bytes: ByteArray) {
            this.bytes = bytes
        }

        override fun delete() {
            bytes = null
        }
    }

    private val directory: File = Files.createTempDirectory("sealed-token").toFile()
    private val keys = SoftKeys()
    private val blob = MemoryBlob()
    private val token = KmpToken("access-secret", "refresh-secret", Instant.fromEpochSeconds(1_900_000_000))

    private fun store(name: String = "a", storage: KmpBlobStorage = blob) =
        SealedTokenStore(AesGcmSealer(keys), storage, name)

    @AfterTest
    fun cleanUp() {
        directory.deleteRecursively()
    }

    @Test
    fun `a written token reads back whole`() = runTest {
        val store = store()

        store.write(token)

        assertEquals(token, store.read())
        assertEquals(token.expiresAt, store.read()?.expiresAt)
        assertEquals("refresh-secret", store.read()?.refreshToken)
    }

    @Test
    fun `an empty store reads null and clear is harmless`() = runTest {
        val store = store()

        assertNull(store.read())
        store.clear()
        assertNull(store.read())
    }

    @Test
    fun `a token without refresh or expiry round-trips`() = runTest {
        val store = store()

        store.write(KmpToken("only"))

        assertEquals(KmpToken("only"), store.read())
    }

    @Test
    fun `clear forgets the token`() = runTest {
        val store = store()

        store.write(token)
        store.clear()

        assertNull(store.read())
        assertNull(blob.bytes)
    }

    @Test
    fun `the stored bytes hold no plaintext and differ on every write`() = runTest {
        val store = store()

        store.write(token)
        val first = blob.bytes!!.copyOf()
        store.write(token)

        assertFalse(first.decodeToString().contains("access-secret"))
        assertFalse(first.decodeToString().contains("refresh-secret"))
        assertNotEquals(first.toList(), blob.bytes!!.toList())
    }

    @Test
    fun `a flipped byte reads as no token`() = runTest {
        val store = store()

        store.write(token)
        blob.bytes = blob.bytes!!.also { it[it.size / 2] = (it[it.size / 2].toInt() xor 1).toByte() }

        assertNull(store.read())
    }

    @Test
    fun `a truncated or empty or oversized blob reads as no token`() = runTest {
        val store = store()

        store.write(token)
        val good = blob.bytes!!

        for (bad in listOf(good.copyOf(good.size - 1), good.copyOf(5), ByteArray(0), ByteArray(300 * 1024))) {
            blob.bytes = bad
            assertNull(store.read())
        }
    }

    @Test
    fun `a blob sealed for another store name does not open`() = runTest {
        store("a").write(token)

        assertNull(store("b").read())
        assertEquals(token, store("a").read())
    }

    @Test
    fun `a lost key reads as empty and the next write starts over`() = runTest {
        val store = store()

        store.write(token)
        keys.lose()

        assertNull(store.read())

        store.write(KmpToken("fresh"))
        assertEquals(KmpToken("fresh"), store.read())
    }

    @Test
    fun `a sealed blob of an unknown format version or garbage json reads as no token`() = runTest {
        val sealer = AesGcmSealer(keys)
        val aad = "ultima-nexus.token-store.v1:a".encodeToByteArray()
        val store = store()

        for (plain in
            listOf(
                byteArrayOf(2) + "{}".encodeToByteArray(),
                byteArrayOf(1) + "not json".encodeToByteArray(),
                byteArrayOf(1) + "{}".encodeToByteArray(),
            )) {
            blob.bytes = sealer.seal(plain, aad)
            assertNull(store.read())
        }
    }

    @Test
    fun `a blank name is refused`() {
        kotlin.test.assertFailsWith<IllegalArgumentException> { store(" ") }
    }

    @Test
    fun `the sealer binds the context and survives only the right one`() {
        val sealer = AesGcmSealer(keys)
        val sealed = sealer.seal("x".encodeToByteArray(), "one".encodeToByteArray())

        assertContentEquals("x".encodeToByteArray(), sealer.open(sealed, "one".encodeToByteArray()))
        assertNull(sealer.open(sealed, "two".encodeToByteArray()))
        assertNull(sealer.open(ByteArray(3), "one".encodeToByteArray()))
    }

    @Test
    fun `the file storage replaces atomically and leaves no temporary file`() = runTest {
        val file = File(directory, "nested/token.bin")
        val storage = FileBlobStorage(file)
        val store = store(storage = storage)

        assertNull(store.read())
        store.write(token)
        store.write(KmpToken("second"))

        assertEquals(KmpToken("second"), store.read())
        assertEquals(listOf("token.bin"), file.parentFile.list()!!.toList())

        store.clear()
        assertFalse(file.exists())
        assertTrue(storage.read() == null)
    }
}
