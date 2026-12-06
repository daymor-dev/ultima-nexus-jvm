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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Flow;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.IsolatedPostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test proving the {@code @ExposeStream} change feed on
 * {@code Order}: a client subscribes to {@code GET /api/orders/stream}
 * over Server-Sent Events, another request creates an order, and the
 * subscriber receives a {@code created} event carrying the new order's
 * id.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    IsolatedPostgresContainerTestConfig.class, AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class OrderStreamFT {

    /** How long to wait for the subscribed feed to deliver the change. */
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    /** How long each create-then-poll attempt waits for the event before retrying. */
    private static final Duration ATTEMPT_WINDOW = Duration.ofMillis(500);

    /** The Server-Sent-Events line prefix carrying the change kind. */
    private static final String EVENT_PREFIX = "event:";

    /** Header the framework's chain reads the bearer token from. */
    private static final String AUTHORIZATION = "Authorization";

    /** The scheme prefixing the token value. */
    private static final String BEARER = "Bearer ";

    /** Roles the token carries: the application's chain authenticates every request. */
    private static final String[] TEST_ROLES = {
        "USER", "ADMIN", "PAYROLL", "FINANCE", "MANAGER"
    };

    /** The random server port the application booted on. */
    @LocalServerPort
    private int port;

    /** Mints the bearer token the framework's chain validates. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    // The client is released with shutdownNow() in the finally block rather than try-with-resources: the
    // subscribed Server-Sent-Events response never completes, so close() would block on it forever.
    @SuppressWarnings("PMD.CloseResource")
    @Test
    void shouldStreamCreatedEventWhenOrderIsCreated() throws IOException, InterruptedException {

        final HttpClient client = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();

        try {

            final BlockingQueue<String> lines = new LinkedBlockingQueue<>();
            final CompletableFuture<HttpResponse<Void>> stream = subscribe(client, lines);

            final String eventLine = createUntilEventReceived(client, lines);
            assertThat(eventLine).startsWith(EVENT_PREFIX).contains("created");
            stream.cancel(true);
        } finally {

            client.shutdownNow();
        }
    }

    private
        CompletableFuture<HttpResponse<Void>> subscribe(final HttpClient client, final BlockingQueue<String> lines) {

        final HttpRequest request = HttpRequest.newBuilder(uri("/api/orders/stream"))
            .header("Accept", "text/event-stream")
            .header(AUTHORIZATION, BEARER + jwtTestFactory.mintForRoles(TEST_ROLES))
            .GET()
            .build();
        return client.sendAsync(request, HttpResponse.BodyHandlers.fromLineSubscriber(new LineCollector(lines)));
    }

    private String createUntilEventReceived(final HttpClient client, final BlockingQueue<String> lines)
        throws IOException, InterruptedException {

        // The change feed is a live broadcast with no replay, so a create only reaches the subscriber once the
        // server-side subscription is active. Retry the create until an event arrives, so the test does not race
        // the subscription's registration; each attempt polls its own short window.
        final long deadline = System.nanoTime() + TIMEOUT.toNanos();

        while (System.nanoTime() < deadline) {

            createOrder(client);
            final String event = pollEvent(lines);

            if (!event.isEmpty()) {

                return event;
            }
        }
        return "";
    }

    private void createOrder(final HttpClient client) throws IOException, InterruptedException {

        final HttpRequest request = HttpRequest.newBuilder(uri("/api/orders"))
            .header("Content-Type", "application/json")
            .header(AUTHORIZATION, BEARER + jwtTestFactory.mintForRoles(TEST_ROLES))
            .POST(HttpRequest.BodyPublishers.ofString("{\"reference\":\"SSE-1\",\"status\":\"DRAFT\",\"paid\":false}"))
            .build();
        client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private String pollEvent(final BlockingQueue<String> lines) throws InterruptedException {

        final long deadline = System.nanoTime() + ATTEMPT_WINDOW.toNanos();

        while (System.nanoTime() < deadline) {

            final String line = lines.poll(ATTEMPT_WINDOW.toMillis(), TimeUnit.MILLISECONDS);

            if (line != null && line.startsWith(EVENT_PREFIX)) {

                return line.trim();
            }
        }
        return "";
    }

    private URI uri(final String path) {

        return URI.create("http://localhost:" + port + path);
    }

    /**
     * Collects each Server-Sent Events line into a shared queue so the
     * test thread can await the {@code event:} line.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class LineCollector implements Flow.Subscriber<String> {

        /** The queue delivered lines are handed to. */
        private final BlockingQueue<String> lines;

        LineCollector(final BlockingQueue<String> queue) {

            this.lines = queue;
        }

        @Override
        public void onSubscribe(final Flow.Subscription newSubscription) {

            newSubscription.request(Long.MAX_VALUE);
        }

        @Override
        public void onNext(final String line) {

            lines.add(line);
        }

        @Override
        public void onError(final Throwable throwable) {

            // The stream is cancelled by the test once the event arrives; errors after that are expected.
        }

        @Override
        public void onComplete() {

            // No terminal handling — the test asserts on the delivered lines.
        }
    }
}
