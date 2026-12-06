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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;

/**
 * Generates the opaque secrets the module hands out and hashes them for storage.
 *
 * <p>
 * A secret is 256 bits of CSPRNG output, so there is no low-entropy guess for a slow hash to frustrate: the stored
 * form is a plain SHA-256, and a lookup by that hash costs one indexed read.
 * </p>
 *
 * {@snippet :
 *
 * String secret = TokenSecrets.generate();
 *
 * String stored = TokenSecrets.hash(secret);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class TokenSecrets {

    /** Bytes of entropy in a secret, before hexadecimal encoding. */
    private static final int SECRET_BYTES = 32;

    /** Names the digest of a stored secret. */
    private static final String DIGEST = "SHA-256";

    /** The source of every secret. */
    private static final SecureRandom RANDOM = new SecureRandom();

    private TokenSecrets() {

        // Not instantiable
    }

    /**
     * A new secret.
     *
     * {@snippet :
     *
     * String secret = TokenSecrets.generate();
     * }
     *
     * @return 64 hexadecimal characters.
     */
    public static String generate() {

        final byte[] bytes = new byte[SECRET_BYTES];
        RANDOM.nextBytes(bytes);

        return HexFormat.of().formatHex(bytes);
    }

    /**
     * The stored form of a secret.
     *
     * {@snippet :
     *
     * String stored = TokenSecrets.hash(presented);
     * }
     *
     * @param  secret the secret as the holder presents it.
     * @return        the hexadecimal SHA-256 of its UTF-8 bytes.
     */
    public static String hash(final String secret) {

        try {

            final MessageDigest digest = MessageDigest.getInstance(DIGEST);

            return HexFormat.of().formatHex(digest.digest(secret.getBytes(StandardCharsets.UTF_8)));
        } catch (final NoSuchAlgorithmException unavailable) {

            throw new IllegalStateException(DIGEST + " is required of every Java platform", unavailable);
        }
    }
}
