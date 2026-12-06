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

/**
 * Remembers which messages have already been handled, so a provider's
 * retry does not run the same work twice.
 *
 * <p>
 * Every provider delivers at least once: a receipt whose acknowledgement is
 * lost to a timeout or a network blip is sent again. Recording each message
 * identifier as it is first seen turns that at-least-once delivery into a
 * single effective handling.
 * </p>
 *
 * <p>
 * Implementations are called from request threads and must be safe to use
 * concurrently. A single-node application can keep the ledger in memory; a
 * clustered one needs a shared store so a retry landing on another instance
 * is still recognised.
 * </p>
 *
 * {@snippet :
 *
 * if (ledger.firstSighting(inbound.messageId())) {
 *
 *     inboundNotificationPort.onInbound(inbound);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    InboundWebhookReceiver
 * @since  0.9.0
 */
@FunctionalInterface
public interface InboundMessageLedger {

    /**
     * Records a message identifier and reports whether it is new.
     *
     * <p>
     * The check and the record are one atomic step, so two concurrent
     * deliveries of the same message cannot both be told they are the
     * first.
     * </p>
     *
     * @param  messageId the provider's identifier for the message.
     * @return           {@code true} when this identifier had not been seen
     *                   before and the work should run.
     */
    boolean firstSighting(String messageId);
}
