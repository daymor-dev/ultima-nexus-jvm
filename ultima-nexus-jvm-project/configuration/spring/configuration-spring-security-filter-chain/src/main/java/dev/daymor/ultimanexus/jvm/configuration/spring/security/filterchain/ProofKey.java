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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.regex.Pattern;

/**
 * The server half of Proof Key for Code Exchange (RFC 7636), plus the one-time
 * codes and {@code state} values broker mode handles.
 *
 * <p>
 * {@code S256} only: the {@code plain} method sends the verifier itself and
 * proves nothing (RFC 9700 §2.1.1). The comparison is constant-time so a
 * verifier cannot be found a byte at a time from response timings.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ProofKey {

    /** The only challenge method accepted. */
    static final String S256 = "S256";

    /** A verifier (RFC 7636 §4.1): 43 to 128 unreserved characters. */
    private static final Pattern VERIFIER = Pattern.compile("[A-Za-z0-9._~-]{43,128}");

    /** An S256 challenge: the unpadded base64url of a SHA-256, always 43 characters. */
    private static final Pattern CHALLENGE = Pattern.compile("[A-Za-z0-9_-]{43}");

    /** A {@code state}: unreserved characters, long enough to be unguessable, short enough to store. */
    private static final Pattern STATE = Pattern.compile("[A-Za-z0-9._~-]{16,512}");

    /** The random bytes in a one-time code. */
    private static final int CODE_BYTES = 32;

    /** The digest every challenge and code hash is computed with. */
    private static final String SHA_256 = "SHA-256";

    /** Encodes without padding, as both RFC 7636 and the code format require. */
    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();

    /** The random source codes are drawn from; thread-safe and costly to seed, so shared. */
    private static final SecureRandom RANDOM = new SecureRandom();

    private ProofKey() {

        // Not instantiable
    }

    /**
     * Whether a value is a well-formed {@code S256} challenge.
     *
     * @param  challenge The value the client sent.
     * @return           {@code true} when it can be a challenge.
     */
    static boolean isChallenge(final String challenge) {

        return CHALLENGE.matcher(challenge).matches();
    }

    /**
     * Whether a value is a well-formed {@code state}.
     *
     * @param  state The value the client sent.
     * @return       {@code true} when it can be stored and echoed back.
     */
    static boolean isState(final String state) {

        return STATE.matcher(state).matches();
    }

    /**
     * Whether a verifier proves the challenge it was sent with.
     *
     * @param  verifier  The verifier presented with the code.
     * @param  challenge The challenge sent when the round trip started.
     * @return           {@code true} when the verifier is well formed and
     *                   its S256 transform is the challenge.
     */
    static boolean verifies(final String verifier, final String challenge) {

        return VERIFIER.matcher(verifier).matches()
            && MessageDigest.isEqual(challengeOf(verifier).getBytes(StandardCharsets.US_ASCII),
                challenge.getBytes(StandardCharsets.US_ASCII));
    }

    /**
     * The {@code S256} challenge of a verifier.
     *
     * @param  verifier The verifier.
     * @return          The unpadded base64url SHA-256 of its ASCII bytes.
     */
    static String challengeOf(final String verifier) {

        return URL_ENCODER.encodeToString(sha256(verifier));
    }

    /**
     * A new one-time code.
     *
     * @return 32 random bytes, unpadded base64url.
     */
    static String newCode() {

        final byte[] secret = new byte[CODE_BYTES];
        RANDOM.nextBytes(secret);

        return URL_ENCODER.encodeToString(secret);
    }

    /**
     * The hash a code is stored under, so a store never holds a redeemable
     * value.
     *
     * @param  code The code.
     * @return      Its unpadded base64url SHA-256.
     */
    static String hashOf(final String code) {

        return URL_ENCODER.encodeToString(sha256(code));
    }

    /**
     * The SHA-256 of a value's ASCII bytes.
     *
     * @param  value The value.
     * @return       The digest.
     */
    private static byte[] sha256(final String value) {

        try {

            return MessageDigest.getInstance(SHA_256).digest(value.getBytes(StandardCharsets.US_ASCII));
        } catch (final NoSuchAlgorithmException absent) {

            throw new IllegalStateException("Every Java platform provides SHA-256, and this one does not.", absent);
        }
    }
}
