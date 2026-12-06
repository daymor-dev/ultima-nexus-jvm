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

import java.util.Objects;
import java.util.concurrent.Executor;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.notification.InboundNotification;
import dev.daymor.ultimanexus.jvm.application.contract.notification.InboundNotificationPort;

/**
 * Accepts a webhook delivery, and hands the message to the application
 * exactly once.
 *
 * <p>
 * The receiver applies the three rules a public delivery endpoint needs,
 * in the order that keeps it cheap to attack: an unsigned or wrongly signed
 * body is rejected before anything else happens; a message already seen is
 * accepted but not handled again; and only a new, authentic message reaches
 * the application's {@link InboundNotificationPort}.
 * </p>
 *
 * <p>
 * The work runs on the supplied executor rather than the request thread, so
 * the provider is acknowledged immediately. Providers treat a slow response
 * as a failure and redeliver, which would turn one slow use case into a
 * stream of duplicates.
 * </p>
 *
 * {@snippet :
 *
 * InboundWebhookReceiver receiver
 *     = new InboundWebhookReceiver(port, verifier, ledger, Executors.newVirtualThreadPerTaskExecutor());
 *
 * Outcome outcome = receiver.receive(rawBody, signature, inbound);
 * }
 *
 * @author Malcolm Rozé
 * @see    InboundNotificationPort
 * @since  0.9.0
 */
public final class InboundWebhookReceiver {

    /** The application seam a new message is handed to. */
    private final InboundNotificationPort port;

    /** Establishes that a delivery came from the provider. */
    private final WebhookSignatureVerifier verifier;

    /** Recognises a redelivery of a message already handled. */
    private final InboundMessageLedger ledger;

    /** Runs the handling off the request thread. */
    private final Executor executor;

    /**
     * Creates a receiver.
     *
     * @param inboundNotificationPort the application seam a new message is
     *                                handed to.
     * @param signatureVerifier       establishes that a delivery is
     *                                authentic.
     * @param messageLedger           recognises a redelivery.
     * @param handlerExecutor         runs the handling off the request
     *                                thread.
     */
    public InboundWebhookReceiver(
        final InboundNotificationPort inboundNotificationPort, final WebhookSignatureVerifier signatureVerifier,
        final InboundMessageLedger messageLedger, final Executor handlerExecutor) {

        this.port = Objects.requireNonNull(inboundNotificationPort, "inboundNotificationPort");
        this.verifier = Objects.requireNonNull(signatureVerifier, "signatureVerifier");
        this.ledger = Objects.requireNonNull(messageLedger, "messageLedger");
        this.executor = Objects.requireNonNull(handlerExecutor, "handlerExecutor");
    }

    /**
     * Receives one delivery.
     *
     * @param  rawBody   the request body exactly as received, which the
     *                   signature is computed over.
     * @param  signature the signature header the provider sent, or
     *                   {@code null} when it sent none.
     * @param  inbound   the delivery parsed into the neutral model.
     * @return           what the receiver did with the delivery.
     */
    public Outcome receive(final byte[] rawBody, final @Nullable String signature, final InboundNotification inbound) {

        Objects.requireNonNull(inbound, "inbound");

        if (!verifier.verify(rawBody, signature)) {

            return Outcome.REJECTED;
        }

        if (!ledger.firstSighting(inbound.messageId())) {

            return Outcome.DUPLICATE;
        }
        executor.execute(() -> port.onInbound(inbound));
        return Outcome.ACCEPTED;
    }

    /**
     * What a receiver did with one delivery.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum Outcome {

        /** The delivery was authentic and new; the work is running. */
        ACCEPTED,

        /**
         * The delivery repeated a message already handled. The provider
         * should still be acknowledged, or it will keep redelivering.
         */
        DUPLICATE,

        /** The delivery carried no valid signature and was discarded. */
        REJECTED
    }
}
