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
 * Exactly what a signature covers: the event id, the timestamp and the body.
 *
 * <p>
 * These three values are grouped because the signature is only meaningful
 * over all of them together — verifying a body without the id and timestamp
 * it was signed with would accept a delivery replayed later or re-pointed at
 * a different event. Passing them as one value makes it impossible to sign
 * one combination and verify another.
 * </p>
 *
 * {@snippet :
 *
 * SignedPayload payload = new SignedPayload("evt_91c2", "1770000000", bodyJson);
 *
 * boolean genuine = StandardWebhookSigner.verify(payload, receivedSignature, secret);
 * }
 *
 * @param  eventId   the event identifier, constant across retries.
 * @param  timestamp the send time as epoch seconds.
 * @param  body      the exact transmitted body.
 * @author           Malcolm Rozé
 * @see              WebhookSigner
 * @since            0.9.0
 */
public record SignedPayload(String eventId, String timestamp, String body) {

    /**
     * Canonical constructor enforcing the required components.
     *
     * @param eventId   the event identifier.
     * @param timestamp the send time as epoch seconds.
     * @param body      the exact transmitted body.
     */
    public SignedPayload {

        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(timestamp, "timestamp");
        Objects.requireNonNull(body, "body");
    }
}
