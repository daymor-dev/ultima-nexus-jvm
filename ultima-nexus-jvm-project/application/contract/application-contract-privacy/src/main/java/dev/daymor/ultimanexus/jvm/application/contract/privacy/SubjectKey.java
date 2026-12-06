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

import java.util.Objects;

/**
 * One data subject's encryption key.
 *
 * <p>
 * The key material a subject's encrypted personal fields are stored under.
 * It exists only so that destroying it erases those fields: a key is
 * created per subject precisely so that one subject's erasure cannot affect
 * another's data.
 * </p>
 *
 * <p>
 * The material is copied on the way in and on the way out, so a caller
 * cannot mutate the key held by the store, and clearing a caller's array
 * after use cannot blank the store's copy. {@code toString} deliberately
 * omits the material: a key logged in a stack trace or a debug line
 * survives in the log after the key itself has been destroyed, which would
 * undo the erasure.
 * </p>
 *
 * {@snippet :
 * SubjectKey key = subjectKeyStore.getOrCreate(subject);
 *
 * byte[] material = key.material();
 *
 * try {
 *
 *     ciphertext = cipher.encrypt(plaintext, material);
 * } finally {
 *
 *     Arrays.fill(material, (byte) 0);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    SubjectKeyStorePort
 * @since  0.9.0
 */
public final class SubjectKey {

    /** The key material, held as the store's own copy. */
    private final byte[] keyMaterial;

    /**
     * Creates a key over a copy of the supplied material.
     *
     * @param material the raw key bytes, never {@code null} or empty.
     */
    public SubjectKey(final byte[] material) {

        Objects.requireNonNull(material, "material");

        if (material.length == 0) {

            throw new IllegalArgumentException("material must not be empty");
        }
        this.keyMaterial = material.clone();
    }

    /**
     * Creates a key over a copy of the supplied material.
     *
     * @param  material the raw key bytes.
     * @return          the subject key.
     */
    public static SubjectKey of(final byte[] material) {

        return new SubjectKey(material);
    }

    /**
     * Returns a copy of the key material.
     *
     * <p>
     * The caller owns the returned array and should clear it once the
     * cipher operation is done, so the key does not outlive its use on the
     * heap.
     * </p>
     *
     * @return a fresh copy of the key bytes.
     */
    public byte[] material() {

        return keyMaterial.clone();
    }

    /**
     * Returns the key length in bytes.
     *
     * @return the material length.
     */
    public int length() {

        return keyMaterial.length;
    }

    /**
     * Returns a description that deliberately excludes the key material.
     *
     * @return the key length, never the bytes.
     */
    @Override
    public String toString() {

        // Rendering the material would leave the key readable in logs after it has been destroyed, defeating the
        // erasure it exists to perform.
        return "SubjectKey[length=" + keyMaterial.length + ']';
    }
}
