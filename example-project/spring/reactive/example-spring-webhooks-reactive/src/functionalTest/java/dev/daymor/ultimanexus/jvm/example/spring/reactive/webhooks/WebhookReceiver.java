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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.webhooks;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSignature;

/**
 * A local HTTP endpoint the webhook deliveries are POSTed to, recording every attempt it receives.
 *
 * <p>
 * It can be told to fail a number of upcoming attempts, so a test can drive the retry path against a real
 * endpoint rather than a mock that agrees with the sender.
 * </p>
 *
 * {@snippet :
 * WebhookReceiver receiver = WebhookReceiver.start();
 * receiver.failNext(1);
 * String endpoint = receiver.endpointUrl();
 * // ... register the endpoint, trigger an event, then read receiver.deliveries()
 * receiver.stop();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class WebhookReceiver {

    /** The status the endpoint answers an accepted delivery with. */
    static final int ACCEPTED_STATUS = 200;

    /** The status the endpoint answers an attempt it is told to fail. */
    static final int UNAVAILABLE_STATUS = 503;

    /** The path the endpoint receives deliveries on. */
    private static final String HOOKS_PATH = "/hooks";

    /** The response length announcing an answer without a body. */
    private static final long NO_BODY = -1L;

    /** The failure count at which the endpoint accepts every attempt. */
    private static final int NO_FAILURES = 0;

    /** The HTTP server the endpoint runs on. */
    private final HttpServer server;

    /** Every attempt the endpoint has received, failed ones included. */
    private final List<ReceivedDelivery> received = new CopyOnWriteArrayList<>();

    /** How many upcoming attempts the endpoint fails before accepting. */
    private final AtomicInteger failuresRemaining = new AtomicInteger();

    private WebhookReceiver(final HttpServer server) {

        this.server = server;
    }

    /**
     * Starts an endpoint on a free local port.
     *
     * @return             the started endpoint.
     * @throws IOException when the server cannot bind a port.
     */
    static WebhookReceiver start() throws IOException {

        final WebhookReceiver receiver = new WebhookReceiver(HttpServer.create(new InetSocketAddress(0), 0));
        receiver.server.createContext(HOOKS_PATH, receiver::record);
        receiver.server.start();
        return receiver;
    }

    /** Stops the endpoint. */
    void stop() {

        server.stop(0);
    }

    /** Forgets every received attempt and accepts every upcoming one. */
    void reset() {

        received.clear();
        failuresRemaining.set(NO_FAILURES);
    }

    /**
     * Fails the given number of upcoming attempts before accepting again.
     *
     * @param attempts how many upcoming attempts to fail.
     */
    void failNext(final int attempts) {

        failuresRemaining.set(attempts);
    }

    /**
     * Returns the URL a subscription registers to reach this endpoint.
     *
     * @return the endpoint URL.
     */
    String endpointUrl() {

        return "http://127.0.0.1:" + server.getAddress().getPort() + HOOKS_PATH;
    }

    /**
     * Returns the attempts received so far, in arrival order.
     *
     * @return a snapshot of the received attempts.
     */
    List<ReceivedDelivery> deliveries() {

        return List.copyOf(received);
    }

    private void record(final HttpExchange exchange) throws IOException {

        final String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        final int status = statusToAnswer();
        received.add(new ReceivedDelivery(headerOf(exchange, WebhookSignature.ID_HEADER),
            headerOf(exchange, WebhookSignature.TIMESTAMP_HEADER),
            headerOf(exchange, WebhookSignature.SIGNATURE_HEADER), body, status));
        exchange.sendResponseHeaders(status, NO_BODY);
        exchange.close();
    }

    private int statusToAnswer() {

        if (failuresRemaining.getAndUpdate(remaining -> Math.max(NO_FAILURES, remaining - 1)) > NO_FAILURES) {

            return UNAVAILABLE_STATUS;
        }
        return ACCEPTED_STATUS;
    }

    private static String headerOf(final HttpExchange exchange, final String name) {

        final String value = exchange.getRequestHeaders().getFirst(name);

        if (value == null) {

            return "";
        }
        return value;
    }

    /**
     * One attempt the local endpoint received.
     *
     * @param  id        the event identifier header.
     * @param  timestamp the send-time header.
     * @param  signature the signature header.
     * @param  body      the exact received body.
     * @param  status    the status the endpoint answered with.
     * @author           Malcolm Rozé
     * @since            0.9.0
     */
    record ReceivedDelivery(String id, String timestamp, String signature, String body, int status) {

        // The exact received bytes, so the signature check runs against what was actually transmitted.
    }
}
