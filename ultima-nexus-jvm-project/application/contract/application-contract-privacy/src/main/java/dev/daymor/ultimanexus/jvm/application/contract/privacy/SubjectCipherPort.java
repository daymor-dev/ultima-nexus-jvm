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
 * Encrypts and decrypts a personal field under a subject's key.
 *
 * <p>
 * The cipher a crypto-shred depends on. Its strength is what makes the
 * strategy an erasure in the eyes of a supervisory authority: destroying
 * the key must leave the ciphertext genuinely unreadable, not merely
 * inconvenient to read.
 * </p>
 *
 * <p>
 * The port is separate from the key store so the two can be replaced
 * independently — an application may keep its keys in a hardware module
 * while using the framework's cipher, or the reverse.
 * </p>
 *
 * {@snippet :
 *
 * String stored = subjectCipher.encrypt("alice@example.com", key);
 *
 * // After the subject is shredded there is no key, and the value stays unreadable.
 * Optional<String> readable = subjectKeyStore.find(subject).flatMap(k -> subjectCipher.decrypt(stored, k));
 * }
 *
 * @author Malcolm Rozé
 * @see    SubjectKeyStorePort
 * @since  0.9.0
 */
public interface SubjectCipherPort {

    /**
     * Encrypts a value under the subject's key.
     *
     * @param  plaintext the value to protect.
     * @param  key       the subject's key.
     * @return           the ciphertext, in a form that can be stored in a
     *                   text column.
     */
    String encrypt(String plaintext, SubjectKey key);

    /**
     * Decrypts a value under the subject's key.
     *
     * <p>
     * Returns empty when the ciphertext cannot be read with this key —
     * which is the expected result for a value written under a key that
     * has since been destroyed and replaced, rather than an error worth
     * failing a read for.
     * </p>
     *
     * @param  ciphertext the stored value.
     * @param  key        the subject's key.
     * @return            the plaintext, or empty when it cannot be read
     *                    with this key.
     */
    Optional<String> decrypt(String ciphertext, SubjectKey key);
}
