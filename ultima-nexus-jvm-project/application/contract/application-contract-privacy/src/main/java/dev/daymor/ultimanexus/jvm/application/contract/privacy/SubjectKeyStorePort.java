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

package dev.daymor.ultimanexus.jvm.application.contract.privacy;

import java.util.Optional;

/**
 * Holds one encryption key per data subject, and destroys it on erasure.
 *
 * <p>
 * This is what makes a crypto-shred an erasure rather than a deletion.
 * Fields declared {@link dev.daymor.ultimanexus.jvm.annotation.PersonalData#encrypted()}
 * are stored under a key belonging to one subject alone; destroying that
 * key renders every value encrypted under it permanently unreadable,
 * wherever those bytes have reached — a replica, an append-only ledger, a
 * backup already taken. No {@code UPDATE} can follow data that far.
 * </p>
 *
 * <p>
 * The security of the whole strategy rests on {@link #destroy(SubjectRef)}
 * being irreversible. An implementation that moves a key to a recycle bin,
 * keeps it in a backup, or soft-deletes its row does not erase anything: the
 * data remains readable to whoever can restore the key, which is precisely
 * what a supervisory authority would object to. Destruction must be as
 * final as the implementation can make it.
 * </p>
 *
 * <p>
 * A key is created on first use and never rotated by the framework: rotating
 * it would require re-encrypting every value under the new key, and a value
 * missed by that pass would become unreadable while the subject still
 * expected to see it.
 * </p>
 *
 * {@snippet :
 *
 * // Encrypting a value on write — the key is created if the subject has none yet.
 * SubjectKey key = subjectKeyStore.getOrCreate(subject);
 *
 * String stored = cipher.encrypt(plaintext, key);
 *
 * // Reading it back — an erased subject has no key, and the value stays unreadable.
 * Optional<String> readable = subjectKeyStore.find(subject).map(k -> cipher.decrypt(stored, k));
 * }
 *
 * @author Malcolm Rozé
 * @see    dev.daymor.ultimanexus.jvm.annotation.ErasureStrategy#CRYPTO_SHRED
 * @since  0.9.0
 */
public interface SubjectKeyStorePort {

    /**
     * Returns the subject's key, creating one if they have none.
     *
     * <p>
     * Called on the write path, where a value must be encrypted before it
     * can be stored. Creation is idempotent under concurrency: two writes
     * for the same subject must not produce two keys, or values encrypted
     * under the losing key become unreadable.
     * </p>
     *
     * @param  subject the data subject whose key is needed.
     * @return         the subject's key, never {@code null}.
     */
    SubjectKey getOrCreate(SubjectRef subject);

    /**
     * Returns the subject's key if it still exists.
     *
     * <p>
     * Called on the read path. An empty result means the key was destroyed
     * — the subject was crypto-shredded — and the stored ciphertext is
     * permanently unreadable. That is the expected outcome after an
     * erasure, not an error.
     * </p>
     *
     * @param  subject the data subject whose key is sought.
     * @return         the key, or empty when it was destroyed or never
     *                 created.
     */
    Optional<SubjectKey> find(SubjectRef subject);

    /**
     * Irreversibly destroys the subject's key.
     *
     * <p>
     * This is the erasure act itself. After it returns, every value
     * encrypted under the key is unreadable by anyone, including the
     * operator, and no subsequent call can bring it back.
     * </p>
     *
     * <p>
     * Destroying a key that does not exist succeeds silently: the
     * post-condition an erasure asks for — this subject has no key — is
     * already satisfied, and failing would make a repeated erasure request
     * an error when it is simply redundant.
     * </p>
     *
     * @param  subject the data subject to shred.
     * @return         {@code true} when a key existed and was destroyed,
     *                 {@code false} when there was none to destroy.
     */
    boolean destroy(SubjectRef subject);
}
