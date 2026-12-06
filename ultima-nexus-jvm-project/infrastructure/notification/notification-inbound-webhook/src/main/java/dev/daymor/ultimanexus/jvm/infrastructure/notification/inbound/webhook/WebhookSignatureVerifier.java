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

package dev.daymor.ultimanexus.jvm.infrastructure.notification.inbound.webhook;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Objects;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.jspecify.annotations.Nullable;

/**
 * Verifies that an inbound webhook really came from the provider that
 * shares its signing secret.
 *
 * <p>
 * A delivery receipt arrives on a public endpoint, so its body is only
 * trustworthy once its signature is checked. The provider signs the raw
 * request body with a shared secret and sends the digest in a header; this
 * verifier recomputes the digest and compares it in constant time, so a
 * comparison cannot leak the expected value one byte at a time.
 * </p>
 *
 * <p>
 * The <em>raw</em> body must be passed in exactly as received. Re-serialising
 * a parsed object changes whitespace and key order, which changes the digest
 * and rejects a genuine delivery.
 * </p>
 *
 * {@snippet :
 *
 * WebhookSignatureVerifier verifier = new WebhookSignatureVerifier("s3cr3t");
 *
 * if (!verifier.verify(rawBody, header)) {
 *
 *     // reject the delivery
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    InboundWebhookReceiver
 * @since  0.9.0
 */
public final class WebhookSignatureVerifier {

    /** The MAC algorithm providers sign webhook bodies with. */
    private static final String ALGORITHM = "HmacSHA256";

    /** The prefix some providers put before the hex digest. */
    private static final String SHA256_PREFIX = "sha256=";

    /** The shared signing secret, or {@code null} when unsigned. */
    @Nullable
    private final byte[] secret;

    /**
     * Creates a verifier for a provider's shared signing secret.
     *
     * @param signingSecret the shared secret the provider signs with; blank
     *                      disables verification, which suits only a
     *                      provider that cannot sign at all.
     */
    public WebhookSignatureVerifier(final @Nullable String signingSecret) {

        if (signingSecret == null || signingSecret.isBlank()) {

            this.secret = null;
        } else {

            this.secret = signingSecret.getBytes(StandardCharsets.UTF_8);
        }
    }

    /**
     * Returns whether this verifier holds a secret to check against.
     *
     * @return {@code true} when a signature is required.
     */
    public boolean enabled() {

        return secret != null;
    }

    /**
     * Returns whether the presented signature matches the body.
     *
     * <p>
     * A verifier with no secret accepts everything, so an application that
     * omits the secret is not silently rejecting genuine deliveries.
     * </p>
     *
     * @param  rawBody   the request body exactly as received.
     * @param  presented the signature the provider sent, with or without
     *                   the {@code sha256=} prefix.
     * @return           {@code true} when the delivery is authentic.
     */
    public boolean verify(final byte[] rawBody, final @Nullable String presented) {

        Objects.requireNonNull(rawBody, "rawBody");

        if (secret == null) {

            return true;
        }

        if (presented == null || presented.isBlank()) {

            return false;
        }
        return MessageDigest.isEqual(expected(rawBody), normalise(presented).getBytes(StandardCharsets.UTF_8));
    }

    private byte[] expected(final byte[] rawBody) {

        try {

            final Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret, ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(rawBody)).getBytes(StandardCharsets.UTF_8);
        } catch (final GeneralSecurityException cause) {

            throw new IllegalStateException("The webhook signing secret was rejected by " + ALGORITHM + '.', cause);
        }
    }

    private static String normalise(final String presented) {

        final String trimmed = presented.trim();

        if (trimmed.regionMatches(true, 0, SHA256_PREFIX, 0, SHA256_PREFIX.length())) {

            return trimmed.substring(SHA256_PREFIX.length());
        }
        return trimmed;
    }
}
