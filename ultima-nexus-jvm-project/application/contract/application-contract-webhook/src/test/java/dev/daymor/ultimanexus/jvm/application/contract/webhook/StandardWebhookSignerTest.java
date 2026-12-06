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
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link StandardWebhookSigner}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StandardWebhookSignerTest {

    /** The event identifier every signature in these tests covers. */
    private static final String EVENT_ID = "evt_91c2";

    /** The body every signature in these tests covers. */
    private static final String PAYLOAD = "{\"type\":\"Order.CREATED\"}";

    /** The secret every signature in these tests is produced under. */
    private static final String SECRET = "whsec_c2VjcmV0LWtleS1tYXRlcmlhbA==";

    /** The instant the signatures are produced at. */
    private static final Instant SENT_AT = Instant.ofEpochSecond(1_770_000_000L);

    /** The epoch-second rendering of {@link #SENT_AT}. */
    private static final String SENT_AT_EPOCH = "1770000000";

    /** A second subscription's secret, proving signatures do not carry across. */
    private static final String OTHER_SECRET = "whsec_b3RoZXItc2VjcmV0";

    /** The MAC algorithm the specification mandates. */
    private static final String ALGORITHM = "HmacSHA256";

    /** The signer under test. */
    private final StandardWebhookSigner signer = new StandardWebhookSigner();

    @Test
    void shouldSignTheConcatenatedIdTimestampAndPayloadWhenSigning()
        throws NoSuchAlgorithmException, InvalidKeyException {

        final WebhookSignature signature = signer.sign(EVENT_ID, SENT_AT, PAYLOAD, SECRET);

        // Recomputed independently of the signer so the test pins the specification's construction, not the
        // implementation's own idea of it: a consumer's off-the-shelf library computes exactly this.
        final String signedContent = EVENT_ID + "." + SENT_AT_EPOCH + "." + PAYLOAD;
        final byte[] keyBytes
            = Base64.getDecoder().decode(SECRET.substring(StandardWebhookSigner.SECRET_PREFIX.length()));
        final Mac mac = Mac.getInstance(ALGORITHM);
        mac.init(new SecretKeySpec(keyBytes, ALGORITHM));
        final String expected = StandardWebhookSigner.VERSION_PREFIX
            + Base64.getEncoder().encodeToString(mac.doFinal(signedContent.getBytes(StandardCharsets.UTF_8)));

        assertThat(signature.signature()).isEqualTo(expected);
    }

    @Test
    void shouldCarryTheEventIdAndEpochTimestampWhenSigning() {

        final WebhookSignature signature = signer.sign(EVENT_ID, SENT_AT, PAYLOAD, SECRET);

        assertThat(signature.id()).isEqualTo(EVENT_ID);
        assertThat(signature.timestamp()).isEqualTo(SENT_AT_EPOCH);
    }

    @Test
    void shouldVerifyItsOwnSignatureWhenUnchanged() {

        final WebhookSignature signature = signer.sign(EVENT_ID, SENT_AT, PAYLOAD, SECRET);

        final boolean genuine = StandardWebhookSigner
            .verify(new SignedPayload(EVENT_ID, signature.timestamp(), PAYLOAD), signature.signature(), SECRET);

        assertThat(genuine).isTrue();
    }

    @Test
    void shouldRejectTheSignatureWhenThePayloadIsAltered() {

        final WebhookSignature signature = signer.sign(EVENT_ID, SENT_AT, PAYLOAD, SECRET);

        final SignedPayload altered
            = new SignedPayload(EVENT_ID, signature.timestamp(), "{\"type\":\"Order.DELETED\"}");

        final boolean genuine = StandardWebhookSigner.verify(altered, signature.signature(), SECRET);

        assertThat(genuine).isFalse();
    }

    @Test
    void shouldRejectTheSignatureWhenTheTimestampIsAltered() {

        final WebhookSignature signature = signer.sign(EVENT_ID, SENT_AT, PAYLOAD, SECRET);

        // Signing the timestamp is what stops a captured delivery being replayed later; if the timestamp were sent
        // but not signed, an attacker could move it forward and the signature would still verify.
        final boolean genuine = StandardWebhookSigner.verify(new SignedPayload(EVENT_ID, "1770009999", PAYLOAD),
            signature.signature(), SECRET);

        assertThat(genuine).isFalse();
    }

    @Test
    void shouldRejectTheSignatureWhenTheSecretDiffers() {

        final WebhookSignature signature = signer.sign(EVENT_ID, SENT_AT, PAYLOAD, SECRET);

        final SignedPayload received = new SignedPayload(EVENT_ID, signature.timestamp(), PAYLOAD);

        final boolean genuine = StandardWebhookSigner.verify(received, signature.signature(), OTHER_SECRET);

        assertThat(genuine).isFalse();
    }

    @Test
    void shouldProduceDifferentSignaturesForDifferentSubscriptionsWhenSigningTheSameEvent() {

        final WebhookSignature first = signer.sign(EVENT_ID, SENT_AT, PAYLOAD, SECRET);
        final WebhookSignature second = signer.sign(EVENT_ID, SENT_AT, PAYLOAD, OTHER_SECRET);

        // Per-subscription secrets are the reason one consumer's leaked secret cannot forge another's deliveries.
        assertThat(first.signature()).isNotEqualTo(second.signature());
    }

    @Test
    void shouldAcceptTheTimestampWithinToleranceWhenChecking() {

        final Instant now = Instant.ofEpochSecond(1_770_000_060L);

        final boolean fresh = StandardWebhookSigner.withinTolerance(SENT_AT_EPOCH, now, Duration.ofMinutes(5));

        assertThat(fresh).isTrue();
    }

    @Test
    void shouldRejectTheTimestampOutsideToleranceWhenChecking() {

        final Instant now = Instant.ofEpochSecond(1_770_000_600L);

        final boolean fresh = StandardWebhookSigner.withinTolerance(SENT_AT_EPOCH, now, Duration.ofMinutes(5));

        assertThat(fresh).isFalse();
    }

    @Test
    void shouldRejectTheTimestampThatIsNotNumericWhenChecking() {

        final boolean fresh = StandardWebhookSigner.withinTolerance("not-a-timestamp", SENT_AT, Duration.ofMinutes(5));

        assertThat(fresh).isFalse();
    }

    @Test
    void shouldPrefixTheGeneratedSecretWhenEncoding() {

        final String secret = StandardWebhookSigner.toSecret(new byte[] {
            1, 2, 3, 4
        });

        assertThat(secret).startsWith("whsec_");
    }

    @Test
    void shouldSignWithThePlainTextSecretWhenItIsNotBase64() {

        // A secret configured by hand rather than generated is still usable key material; failing every delivery
        // over an encoding detail the scheme does not require would be a configuration trap.
        final WebhookSignature signature = signer.sign(EVENT_ID, SENT_AT, PAYLOAD, "plain-text-secret!!");

        assertThat(signature.signature()).startsWith("v1,");
    }
}
