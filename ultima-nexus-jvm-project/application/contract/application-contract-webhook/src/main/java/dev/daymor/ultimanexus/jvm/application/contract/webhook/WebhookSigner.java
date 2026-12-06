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

import java.time.Instant;

/**
 * Produces the signature a consumer verifies a delivery's authenticity with.
 *
 * <p>
 * Signing is a separate port from sending so that an application can move to
 * a different scheme — an asymmetric signature, or keys held in an external
 * manager — without touching the delivery pipeline. The default
 * implementation follows the Standard Webhooks specification, which is what
 * lets consumers verify with an off-the-shelf library instead of code
 * written against this application in particular.
 * </p>
 *
 * {@snippet :
 *
 * WebhookSignature signature = signer.sign("evt_91c2", Instant.now(), payloadJson, secret);
 * }
 *
 * @author Malcolm Rozé
 * @see    StandardWebhookSigner
 * @since  0.9.0
 */
@FunctionalInterface
public interface WebhookSigner {

    /**
     * Signs one delivery.
     *
     * <p>
     * The payload must be the exact body that will be transmitted. Signing a
     * different rendering of the same data — re-serialized, reordered, or
     * differently whitespaced — produces a signature the consumer cannot
     * reproduce, and the delivery is rejected as forged.
     * </p>
     *
     * @param  eventId the event identifier, constant across retries.
     * @param  sentAt  the send time.
     * @param  payload the exact body being transmitted.
     * @param  secret  the subscription's signing secret.
     * @return         the signature headers to send with the delivery.
     */
    WebhookSignature sign(String eventId, Instant sentAt, String payload, String secret);
}
