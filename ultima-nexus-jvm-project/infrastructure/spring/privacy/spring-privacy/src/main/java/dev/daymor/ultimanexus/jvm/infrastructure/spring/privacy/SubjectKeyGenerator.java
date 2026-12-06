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

import java.security.NoSuchAlgorithmException;

import javax.crypto.KeyGenerator;

import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectKey;

/**
 * Generates the AES key a subject's encrypted fields are stored under.
 *
 * <p>
 * Keys are 256-bit, the size current guidance treats as the default for new
 * systems and the size at which cryptographic erasure is accepted as
 * genuine erasure by European supervisory authorities.
 * </p>
 *
 * {@snippet :
 *
 * SubjectKey key = keyGenerator.generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    SubjectKey
 * @since  0.9.0
 */
public final class SubjectKeyGenerator {

    /** The key algorithm generated keys belong to. */
    private static final String KEY_ALGORITHM = "AES";

    /** The generated key size in bits. */
    private static final int KEY_SIZE_BITS = 256;

    /**
     * Generates a fresh subject key.
     *
     * @return the generated key.
     */
    public SubjectKey generate() {

        try {

            final KeyGenerator generator = KeyGenerator.getInstance(KEY_ALGORITHM);
            generator.init(KEY_SIZE_BITS);
            return SubjectKey.of(generator.generateKey().getEncoded());
        } catch (final NoSuchAlgorithmException e) {

            throw new IllegalStateException("The platform provides no AES key generator", e);
        }
    }
}
