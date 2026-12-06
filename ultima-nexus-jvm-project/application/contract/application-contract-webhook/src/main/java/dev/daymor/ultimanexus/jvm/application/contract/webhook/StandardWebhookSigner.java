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

package dev.daymor.ultimanexus.jvm.application.contract.webhook;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Objects;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Signs deliveries per the Standard Webhooks specification.
 *
 * <p>
 * The signed content is the event id, the timestamp and the body joined with
 * full stops, hashed with HMAC-SHA256 under the subscription's secret and
 * emitted base64-encoded behind a {@code v1,} version marker. Signing all
 * three together — rather than the body alone — is what binds a delivery to
 * one occurrence at one moment: a captured delivery cannot be replayed later
 * or re-pointed at a different event without the signature failing.
 * </p>
 *
 * <p>
 * Secrets are handled in the specification's {@code whsec_}-prefixed form.
 * The prefix identifies the value as a webhook secret if it is ever leaked
 * into a log or a support ticket; it is stripped before use, and the
 * remainder is base64-decoded to recover the key bytes.
 * </p>
 *
 * {@snippet :
 *
 * WebhookSigner signer = new StandardWebhookSigner();
 *
 * WebhookSignature signature = signer.sign("evt_91c2", Instant.now(), payloadJson, "whsec_c2VjcmV0");
 *
 * SignedPayload received = new SignedPayload("evt_91c2", signature.timestamp(), payloadJson);
 *
 * boolean genuine = StandardWebhookSigner.verify(received, signature.signature(), "whsec_c2VjcmV0");
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookSigner
 * @since  0.9.0
 */
public final class StandardWebhookSigner implements WebhookSigner {

    /** The specification's prefix identifying a symmetric signing secret. */
    public static final String SECRET_PREFIX = "whsec_";

    /** The version marker preceding a symmetric signature. */
    public static final String VERSION_PREFIX = "v1,";

    /**
     * The default tolerance a receiver should accept a timestamp within.
     *
     * <p>
     * Five minutes is the specification's recommendation: wide enough to
     * absorb ordinary clock drift between two hosts, narrow enough that a
     * captured delivery stops being replayable quickly.
     * </p>
     */
    public static final Duration DEFAULT_TOLERANCE = Duration.ofMinutes(5);

    /** The MAC algorithm the specification mandates. */
    private static final String ALGORITHM = "HmacSHA256";

    /** The separator joining id, timestamp and payload before hashing. */
    private static final String SEPARATOR = ".";

    /** The name reported when the signed body is missing. */
    private static final String PAYLOAD_ARGUMENT = "payload";

    @Override
    public
        WebhookSignature sign(final String eventId, final Instant sentAt, final String payload, final String secret) {

        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(sentAt, "sentAt");
        Objects.requireNonNull(payload, PAYLOAD_ARGUMENT);
        Objects.requireNonNull(secret, "secret");

        final String timestamp = Long.toString(sentAt.getEpochSecond());
        final String signature = VERSION_PREFIX + hash(new SignedPayload(eventId, timestamp, payload), secret);
        return new WebhookSignature(eventId, timestamp, signature);
    }

    /**
     * Verifies a received signature against a recomputed one.
     *
     * <p>
     * The comparison is constant-time: returning as soon as two signatures
     * differ would leak, through timing, how much of a guess was correct,
     * which is enough to reconstruct a valid signature byte by byte.
     * </p>
     *
     * @param  payload   the received id, timestamp and body.
     * @param  signature the received signature header value.
     * @param  secret    the subscription's signing secret.
     * @return           {@code true} when the signature is genuine.
     */
    public static boolean verify(final SignedPayload payload, final String signature, final String secret) {

        Objects.requireNonNull(payload, PAYLOAD_ARGUMENT);
        Objects.requireNonNull(signature, "signature");
        final String expected = VERSION_PREFIX + hash(payload, secret);
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
            signature.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Returns whether a timestamp falls within the tolerance window.
     *
     * @param  timestamp the received timestamp, as epoch seconds.
     * @param  now       the current instant.
     * @param  tolerance the accepted drift either side of {@code now}.
     * @return           {@code true} when the delivery is fresh enough.
     */
    public static boolean withinTolerance(final String timestamp, final Instant now, final Duration tolerance) {

        Objects.requireNonNull(timestamp, "timestamp");
        Objects.requireNonNull(now, "now");
        Objects.requireNonNull(tolerance, "tolerance");

        final long seconds;

        try {

            seconds = Long.parseLong(timestamp.trim());
        } catch (final NumberFormatException exception) {

            return false;
        }
        return Math.abs(now.getEpochSecond() - seconds) <= tolerance.toSeconds();
    }

    /**
     * Generates a signing secret in the specification's prefixed form.
     *
     * @param  keyBytes the raw random key material.
     * @return          the {@code whsec_}-prefixed base64 secret.
     */
    public static String toSecret(final byte[] keyBytes) {

        Objects.requireNonNull(keyBytes, "keyBytes");
        return SECRET_PREFIX + Base64.getEncoder().encodeToString(keyBytes);
    }

    private static String hash(final SignedPayload payload, final String secret) {

        final String signedContent = payload.eventId() + SEPARATOR + payload.timestamp() + SEPARATOR + payload.body();

        try {

            final Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(keyBytesOf(secret), ALGORITHM));
            return Base64.getEncoder().encodeToString(mac.doFinal(signedContent.getBytes(StandardCharsets.UTF_8)));
        } catch (final NoSuchAlgorithmException | InvalidKeyException exception) {

            throw new IllegalStateException("Unable to sign the webhook delivery", exception);
        }
    }

    private static byte[] keyBytesOf(final String secret) {

        final String encoded;

        if (secret.startsWith(SECRET_PREFIX)) {

            encoded = secret.substring(SECRET_PREFIX.length());
        } else {

            encoded = secret;
        }

        try {

            return Base64.getDecoder().decode(encoded);
        } catch (final IllegalArgumentException exception) {

            // A secret supplied as plain text rather than base64 is still usable key material; rejecting it would
            // fail deliveries for a configuration mistake the signature scheme does not actually require.
            return encoded.getBytes(StandardCharsets.UTF_8);
        }
    }
}
