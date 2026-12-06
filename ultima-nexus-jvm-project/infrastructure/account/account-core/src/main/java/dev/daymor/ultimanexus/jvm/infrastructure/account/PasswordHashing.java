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

import java.util.Map;
import java.util.Objects;

import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Hashes and checks passwords with Argon2id.
 *
 * <p>
 * New hashes use Argon2id with at least the OWASP minimum cost (19 MiB, 2 iterations, 1 lane); a configuration below
 * it is refused when the service is built. Stored hashes keep the {@code {argon2}} or {@code {bcrypt}} prefix of the
 * delegating encoder, so a hash written by an earlier system still verifies, and {@link #needsRehash} reports a
 * hash whose cost is below the configured one, or of another algorithm, so the next successful sign-in replaces it.
 * </p>
 *
 * <p>
 * The dummy hash a sign-in for an unknown name is checked against is generated here, at construction, with the
 * configured cost: a constant copied into the source falls behind the parameters and makes an unknown name answer
 * measurably faster than a known one.
 * </p>
 *
 * <p>
 * The methods block for tens of milliseconds. A reactive caller runs them on a scheduler meant for blocking work.
 * </p>
 *
 * {@snippet :
 *
 * PasswordHashing hashing = PasswordHashing.withDefaults();
 *
 * String stored = hashing.encode(submitted);
 *
 * boolean correct = hashing.matches(submitted, stored);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class PasswordHashing {

    /** The least memory, in KiB, a new hash may cost (OWASP Password Storage Cheat Sheet: 19 MiB). */
    public static final int MINIMUM_MEMORY_KIB = 19_456;

    /** The fewest iterations a new hash may cost. */
    public static final int MINIMUM_ITERATIONS = 2;

    /** The id and prefix of Argon2id hashes. */
    private static final String ARGON2 = "argon2";

    /** The id and prefix of bcrypt hashes, which verify but are never written. */
    private static final String BCRYPT = "bcrypt";

    /** Bytes of salt in a new hash. */
    private static final int SALT_BYTES = 16;

    /** Bytes of output in a new hash. */
    private static final int HASH_BYTES = 32;

    /** Encodes new hashes and verifies stored ones. */
    private final PasswordEncoder encoder;

    /** A hash of a secret nobody holds, at the configured cost. */
    private final String unknownUserHash;

    /**
     * Creates the service.
     *
     * @param memoryKib   the memory cost of a new hash, in KiB; at least {@value #MINIMUM_MEMORY_KIB}.
     * @param iterations  the iteration count of a new hash; at least {@value #MINIMUM_ITERATIONS}.
     * @param parallelism the lanes of a new hash; at least 1.
     */
    public PasswordHashing(final int memoryKib, final int iterations, final int parallelism) {

        if (memoryKib < MINIMUM_MEMORY_KIB || iterations < MINIMUM_ITERATIONS || parallelism < 1) {

            throw new IllegalArgumentException("Argon2id needs at least "
                + MINIMUM_MEMORY_KIB
                + " KiB of memory, "
                + MINIMUM_ITERATIONS
                + " iterations and 1 lane (the OWASP minimum); got "
                + memoryKib
                + " KiB, "
                + iterations
                + " iterations and "
                + parallelism
                + " lanes.");
        }
        final Argon2PasswordEncoder argon2
            = new Argon2PasswordEncoder(SALT_BYTES, HASH_BYTES, parallelism, memoryKib, iterations);

        this.encoder
            = new DelegatingPasswordEncoder(ARGON2, Map.of(ARGON2, argon2, BCRYPT, new BCryptPasswordEncoder()));
        this.unknownUserHash = encoder.encode(TokenSecrets.generate());
    }

    /**
     * A service at the OWASP minimum cost.
     *
     * {@snippet :
     *
     * PasswordHashing hashing = PasswordHashing.withDefaults();
     * }
     *
     * @return the service.
     */
    public static PasswordHashing withDefaults() {

        return new PasswordHashing(MINIMUM_MEMORY_KIB, MINIMUM_ITERATIONS, 1);
    }

    /**
     * Hashes a password.
     *
     * @param  raw the password exactly as submitted.
     * @return     the stored form, prefixed with {@code {argon2}}.
     */
    public String encode(final String raw) {

        return encoder.encode(Objects.requireNonNull(raw, "raw"));
    }

    /**
     * Checks a password against its stored form.
     *
     * @param  raw    the submitted password.
     * @param  stored the stored form.
     * @return        {@code true} when they match; {@code false} for a mismatch and for a stored form no encoder
     *                reads.
     */
    public boolean matches(final String raw, final String stored) {

        try {

            return encoder.matches(raw, stored);
        } catch (final IllegalArgumentException unreadable) {

            return false;
        }
    }

    /**
     * Whether a stored hash should be replaced after a successful sign-in.
     *
     * @param  stored the stored form.
     * @return        {@code true} for a bcrypt hash and for an Argon2id hash costing less than the configured one.
     */
    public boolean needsRehash(final String stored) {

        try {

            return encoder.upgradeEncoding(stored);
        } catch (final IllegalArgumentException unreadable) {

            return true;
        }
    }

    /**
     * The hash an unknown username is checked against.
     *
     * @return a hash at the configured cost of a secret nobody holds.
     */
    String dummyHash() {

        return unknownUserHash;
    }
}
