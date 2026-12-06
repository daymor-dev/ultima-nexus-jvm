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

import java.util.Objects;

/**
 * The signature headers accompanying one signed delivery.
 *
 * <p>
 * These are the three Standard Webhooks headers a consumer verifies with:
 * the event id, the send timestamp, and the signature over both plus the
 * body. The timestamp is signed rather than merely sent so that an attacker
 * who captures a delivery cannot replay it later — a receiver rejects one
 * whose timestamp falls outside its tolerance, and the timestamp cannot be
 * edited without invalidating the signature.
 * </p>
 *
 * {@snippet :
 *
 * WebhookSignature signature = signer.sign(event.id(), Instant.now(), body, secret);
 *
 * headers.put(WebhookSignature.ID_HEADER, signature.id());
 * headers.put(WebhookSignature.TIMESTAMP_HEADER, signature.timestamp());
 * headers.put(WebhookSignature.SIGNATURE_HEADER, signature.signature());
 * }
 *
 * @param  id        the event identifier, constant across retries.
 * @param  timestamp the send time as epoch seconds.
 * @param  signature the versioned signature, such as {@code "v1,<base64>"}.
 * @author           Malcolm Rozé
 * @see              WebhookSigner
 * @since            0.9.0
 */
public record WebhookSignature(String id, String timestamp, String signature) {

    /** The header carrying the event's identifier. */
    public static final String ID_HEADER = "webhook-id";

    /** The header carrying the send time as epoch seconds. */
    public static final String TIMESTAMP_HEADER = "webhook-timestamp";

    /** The header carrying the signature over id, timestamp and body. */
    public static final String SIGNATURE_HEADER = "webhook-signature";

    /**
     * Canonical constructor enforcing the required components.
     *
     * @param id        the event identifier.
     * @param timestamp the send time as epoch seconds.
     * @param signature the versioned signature.
     */
    public WebhookSignature {

        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(timestamp, "timestamp");
        Objects.requireNonNull(signature, "signature");
    }
}
