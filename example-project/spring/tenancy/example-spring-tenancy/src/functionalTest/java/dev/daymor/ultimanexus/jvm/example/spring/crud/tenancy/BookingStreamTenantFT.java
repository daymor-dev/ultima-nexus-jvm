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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancy;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Proves {@code @TenantScoped} narrows the live change feed to the active tenant.
 *
 * <p>
 * The feed is an open Server-Sent Events response, so the case reads it on a background thread while both tenants
 * keep filing bookings, and asserts the subscriber saw its own tenant's booking and never the other tenant's. The
 * subscription is asynchronous and events committed before it are not replayed, so the writes repeat until the
 * subscriber has seen one of its own.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerTestConfig.class)
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class BookingStreamTenantFT {

    /** The booking collection. */
    private static final String BOOKINGS = "/api/bookings";

    /** The booking change feed. */
    private static final String FEED = BOOKINGS + "/stream";

    /** How long a feed may take to deliver an event. */
    private static final Duration PATIENCE = Duration.ofSeconds(30);

    /** The prefix of the guests the second tenant files. */
    private static final String GLOBEX_PREFIX = "globex-guest-";

    /** The prefix of the guests the first tenant files. */
    private static final String ACME_PREFIX = "acme-guest-";

    /** The status of a created booking. */
    private static final int CREATED = 201;

    /** How often the writes repeat while the listener subscribes. */
    private static final Duration POLL = Duration.ofMillis(500);

    /** The port the application bound to. */
    @LocalServerPort
    private int port;

    /** The HTTP client every request goes through. */
    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    void shouldDeliverOnlyTheSubscribersTenantsChanges() {

        final List<String> received = new CopyOnWriteArrayList<>();
        final CompletableFuture<Void> listening
            = http.sendAsync(request(FEED, BookingRows.ACME).build(), HttpResponse.BodyHandlers.ofLines())
                .thenAccept(response -> response.body().forEach(received::add));
        final AtomicInteger round = new AtomicInteger();

        try {

            await().atMost(PATIENCE).pollInterval(POLL).untilAsserted(() -> {

                final int attempt = round.incrementAndGet();

                file(BookingRows.GLOBEX, GLOBEX_PREFIX + attempt);
                file(BookingRows.ACME, ACME_PREFIX + attempt);
                assertThat(String.join("\n", received)).contains(ACME_PREFIX + attempt);
            });
        } finally {

            listening.cancel(true);
        }

        assertThat(String.join("\n", received)).contains(ACME_PREFIX).doesNotContain(GLOBEX_PREFIX);
    }

    private void file(final String tenant, final String guest) throws IOException, InterruptedException {

        final HttpRequest request = request(BOOKINGS, tenant).header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString("{\"guest\":\"" + guest + "\"}"))
            .build();

        assertThat(http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode()).isEqualTo(CREATED);
    }

    private HttpRequest.Builder request(final String path, final String tenant) {

        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .header(BookingRows.TENANT_HEADER, tenant);
    }
}
