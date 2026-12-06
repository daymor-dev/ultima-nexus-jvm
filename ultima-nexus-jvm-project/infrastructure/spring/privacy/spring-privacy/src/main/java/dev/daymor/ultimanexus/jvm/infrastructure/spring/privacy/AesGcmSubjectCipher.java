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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.Optional;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectCipherPort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectKey;

/**
 * Encrypts personal fields with AES-GCM under a subject's own key.
 *
 * <p>
 * AES-GCM is the authenticated mode current guidance recommends for new
 * code: it provides confidentiality and integrity in one pass, and unlike
 * the older CBC construction it is not exposed to padding-oracle attacks.
 * A fresh 12-byte initialisation vector is drawn per encryption and stored
 * alongside the ciphertext, because reusing an IV under one key is the
 * single mistake that breaks the mode outright — it lets an attacker
 * recover the authentication subkey and forge values.
 * </p>
 *
 * <p>
 * The stored form is {@code base64(iv || ciphertext || tag)}, so an
 * encrypted field is a plain text column that needs no schema support
 * beyond the width to hold it.
 * </p>
 *
 * {@snippet :
 *
 * SubjectKey key = subjectKeyStore.getOrCreate(subject);
 *
 * String stored = cipher.encrypt("alice@example.com", key);
 *
 * Optional<String> readable = cipher.decrypt(stored, key);
 * }
 *
 * @author Malcolm Rozé
 * @see    SubjectCipherPort
 * @since  0.9.0
 */
public final class AesGcmSubjectCipher implements SubjectCipherPort {

    /** The transformation this cipher applies. */
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";

    /** The key algorithm the subject key material belongs to. */
    private static final String KEY_ALGORITHM = "AES";

    /** The initialisation-vector length in bytes, per the mode's recommendation. */
    private static final int IV_LENGTH = 12;

    /** The authentication-tag length in bits. */
    private static final int TAG_LENGTH_BITS = 128;

    /** The source of initialisation vectors. */
    private final SecureRandom random;

    /**
     * Creates a cipher drawing initialisation vectors from a fresh
     * {@link SecureRandom}.
     */
    public AesGcmSubjectCipher() {

        this(new SecureRandom());
    }

    /**
     * Creates a cipher drawing initialisation vectors from the supplied
     * source.
     *
     * @param random the randomness source, never {@code null}.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "The randomness source is a shared collaborator by design — copying it would defeat the "
            + "point of injecting one, and SecureRandom carries no state a caller could corrupt.")
    public AesGcmSubjectCipher(final SecureRandom random) {

        this.random = random;
    }

    @Override
    public String encrypt(final String plaintext, final SubjectKey key) {

        final byte[] iv = new byte[IV_LENGTH];
        random.nextBytes(iv);
        final byte[] material = key.material();

        try {

            final Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(material, KEY_ALGORITHM),
                new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            final byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            final byte[] combined = new byte[iv.length + ciphertext.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(ciphertext, 0, combined, iv.length, ciphertext.length);
            return Base64.getEncoder().encodeToString(combined);
        } catch (final GeneralSecurityException e) {

            throw new IllegalStateException("Unable to encrypt a personal field under the subject's key", e);
        } finally {

            Arrays.fill(material, (byte) 0);
        }
    }

    @Override
    public Optional<String> decrypt(final String ciphertext, final SubjectKey key) {

        final byte[] material = key.material();

        try {

            return Optional.of(decryptWith(ciphertext, material));
        } catch (final GeneralSecurityException | IllegalArgumentException e) {

            // A value written under a key that has since been replaced cannot be read with the current one, and an
            // erased subject's ciphertext is unreadable by design — neither is an error worth failing a read for.
            return Optional.empty();
        } finally {

            Arrays.fill(material, (byte) 0);
        }
    }

    private static String decryptWith(final String ciphertext, final byte[] material) throws GeneralSecurityException {

        final byte[] combined = Base64.getDecoder().decode(ciphertext);

        if (combined.length <= IV_LENGTH) {

            throw new IllegalArgumentException("ciphertext is shorter than its initialisation vector");
        }
        final byte[] iv = Arrays.copyOfRange(combined, 0, IV_LENGTH);
        final byte[] body = Arrays.copyOfRange(combined, IV_LENGTH, combined.length);
        final Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(material, KEY_ALGORITHM),
            new GCMParameterSpec(TAG_LENGTH_BITS, iv));
        return new String(cipher.doFinal(body), StandardCharsets.UTF_8);
    }
}
