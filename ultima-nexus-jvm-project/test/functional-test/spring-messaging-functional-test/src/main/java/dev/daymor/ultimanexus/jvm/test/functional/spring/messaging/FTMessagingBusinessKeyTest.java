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

package dev.daymor.ultimanexus.jvm.test.functional.spring.messaging;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.stream.binder.test.InputDestination;
import org.springframework.cloud.stream.binder.test.OutputDestination;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.event.LookupRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Functional test interface for the request/reply lookup by business key of a message-driven entity that declares
 * {@code @BusinessKey}, on the servlet and on the reactive stack.
 *
 * <p>
 * The suite saves a row with a save message, asks for it with a {@link LookupRequest} on the
 * {@code entityFindByBusinessKey-in-0} binding and reads the reply from {@code entityFindByBusinessKey-out-0}: the
 * reply of the saved key is {@code FOUND}, carries the row and the request's {@code correlationId}, and the reply of a
 * key no row holds is {@code NOT_FOUND}, carries no row and does not repeat the key. A reactive consumer applies the
 * save asynchronously, so the lookup of the saved key is repeated, bounded by {@link #MESSAGING_TIMEOUT}, until it is
 * found.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    MessagingCommandHarness
 * @since  0.9.0
 */
public interface FTMessagingBusinessKeyTest extends MessagingCommandHarness {

    /** The save consumer operation suffix. */
    String SAVE = "Save";

    /** The lookup function's operation suffix. */
    String LOOKUP = "FindByBusinessKey";

    /** The header a requester matches its reply by. */
    String CORRELATION_ID = "correlationId";

    /** The correlation id the suite sends and expects back. */
    String CORRELATION = "ft-correlation";

    /** Maximum wait for a reply. */
    Duration MESSAGING_TIMEOUT = Duration.ofSeconds(15);

    /** How long one attempt waits for a reply, in milliseconds. */
    long RECEIVE_MILLIS = 500L;

    /** The reply outcome of a found row. */
    String FOUND = "\"FOUND\"";

    /** The reply outcome of a key no visible row holds. */
    String NOT_FOUND = "\"NOT_FOUND\"";

    /**
     * Returns the test binder output the replies are read from.
     *
     * @return the test binder output destination
     */
    OutputDestination getOutput();

    /**
     * Returns the request payload naming the key the save payload persists.
     *
     * @return a JSON object naming every key property
     */
    String getBusinessKeyRequestPayload();

    /**
     * Returns a request payload naming a key no saved row holds.
     *
     * @return a JSON object naming every key property
     */
    String getAbsentBusinessKeyRequestPayload();

    /**
     * Asserts the reply of a saved key carries the row.
     */
    @Test
    @DisplayName("A lookup request of a saved key is answered with the row")
    default void shouldReplyWithTheRowWhenTheBusinessKeyIsSaved() {

        assertThat(text(foundReply())).contains(FOUND).contains(sampleOf(getBusinessKeyRequestPayload()));
    }

    /**
     * Asserts the reply carries the request's correlation id and no header choosing where it goes.
     */
    @Test
    @DisplayName("A lookup reply carries the correlation id of its request")
    default void shouldCopyTheCorrelationIdOntoTheReply() {

        assertThat(foundReply().getHeaders().get(CORRELATION_ID)).hasToString(CORRELATION);
    }

    /**
     * Asserts the reply of a key no row holds is {@code NOT_FOUND}, with no row and without the key.
     */
    @Test
    @DisplayName("A lookup request of an absent key is answered not found")
    default void shouldReplyNotFoundWhenNoRowHoldsTheBusinessKey() {

        final String absent = getAbsentBusinessKeyRequestPayload();
        final AtomicReference<Message<byte[]>> reply = new AtomicReference<>();

        await().atMost(MESSAGING_TIMEOUT).until(() -> {

            reply.set(ask(absent));
            return reply.get() != null;
        });

        assertThat(text(reply.get())).contains(NOT_FOUND).doesNotContain(sampleOf(absent));
    }

    private Message<byte[]> foundReply() {

        sendMessage(EventType.CREATED, SAVE, "", getSavePayload());
        final AtomicReference<Message<byte[]>> reply = new AtomicReference<>();

        await().atMost(MESSAGING_TIMEOUT).until(() -> {

            reply.set(ask(getBusinessKeyRequestPayload()));
            return reply.get() != null && text(reply.get()).contains(FOUND);
        });
        return reply.get();
    }

    private @Nullable Message<byte[]> ask(final String payload) {

        final String function = getConsumerPrefix() + LOOKUP;
        final InputDestination input = getInput();
        final LookupRequest request = new LookupRequest(getEntityType(), payload, getMessageTenant());

        input.send(MessageBuilder.withPayload(request).setHeader(CORRELATION_ID, CORRELATION).build(),
            function + "-in-0");
        return getOutput().receive(RECEIVE_MILLIS, function + "-out-0");
    }

    private static String text(final Message<byte[]> reply) {

        return new String(reply.getPayload(), StandardCharsets.UTF_8);
    }

    // The first key value of the payload: what the reply must carry when found and must not repeat when absent.
    private static String sampleOf(final String payload) {

        final int colon = payload.indexOf(':');
        final String value = payload.substring(colon + 1).replaceAll("[\"{}]", "");
        return value.split(",")[0].strip();
    }
}
