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

package dev.daymor.ultimanexus.jvm.infrastructure.client.jdk;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientException;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientStreamTransport;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientTransport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link JdkHttpClientStreamTransport}, driven against a
 * loopback {@link HttpServer}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JdkHttpClientStreamTransportTest {

    /** Sample logical service name. */
    private static final String SERVICE = "companies";

    /** The status the loopback feed answers with. */
    private static final int STATUS_OK = 200;

    /** The change-feed path. */
    private static final String EVENTS = "/events";

    /** The value recorded when a request carries no {@code Upgrade} header. */
    private static final String NO_UPGRADE = "none";

    /** How long a test waits for the loopback server to receive a streamed call. */
    private static final Duration STREAM_WAIT = Duration.ofSeconds(5);

    /** How long a held feed stays open at most, well past {@link #STREAM_WAIT}. */
    private static final Duration FEED_HOLD = Duration.ofSeconds(15);

    /** The one event every feed emits. */
    private static final String CHANGED_EVENT = "event: changed\n\n";

    /** Completed when a test ends, releasing a held feed. */
    private final CompletableFuture<Boolean> released = new CompletableFuture<>();

    /** The loopback server standing in for the downstream service. */
    private HttpServer server;

    /** The client the transport under test opens its feeds through. */
    private HttpClient client;

    /** The transport under test, pointed at the loopback server. */
    private JdkHttpClientStreamTransport transport;

    @BeforeEach
    void startServer() throws IOException {

        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        final String baseUrl = "http://localhost:" + server.getAddress().getPort();
        client = HttpClient.newHttpClient();
        transport = new JdkHttpClientStreamTransport(Map.of(SERVICE, new JdkServiceEndpoint(baseUrl, client, null)));
    }

    @AfterEach
    void stopServer() {

        released.complete(Boolean.TRUE);
        transport.close();
        server.stop(0);
    }

    @Test
    void shouldTerminateClientWhenTransportIsClosed() throws InterruptedException {

        transport.close();

        assertThat(client.awaitTermination(STREAM_WAIT)).isTrue();
    }

    @Test
    void shouldCancelOpenFeedWhenTransportIsClosed() throws InterruptedException {

        final CompletableFuture<Boolean> opened = holdFeedOpen();
        transport.stream(SERVICE, EVENTS, () -> {

            // events are irrelevant: only the connection's fate is inspected
        });
        opened.orTimeout(STREAM_WAIT.toMillis(), TimeUnit.MILLISECONDS).join();

        transport.close();

        assertThat(client.awaitTermination(STREAM_WAIT)).isTrue();
    }

    @Test
    void shouldOpenStreamWithoutH2cUpgradeWhenBaseUrlIsCleartext() {

        final CompletableFuture<String> upgrade = captureUpgrade();

        final ClientStreamTransport.StreamSubscription subscription = transport.stream(SERVICE, EVENTS, () -> {

            // events are irrelevant: only the request that opened the stream is inspected
        });

        try {

            assertThat(upgrade).succeedsWithin(STREAM_WAIT).isEqualTo(NO_UPGRADE);
        } finally {

            subscription.cancel();
        }
    }

    @Test
    void shouldFailWhenServiceHasNoConfiguredBaseUrl() {

        try (JdkHttpClientStreamTransport unconfigured = new JdkHttpClientStreamTransport(Map.of())) {

            assertThatThrownBy(() -> unconfigured.stream(SERVICE, EVENTS, () -> {

                // never opened: the service has no endpoint
            })).isInstanceOf(ClientException.class).hasMessageContaining(SERVICE);
        }
    }

    @Test
    void shouldNotBeRequestResponseTransportSoNeitherRoleHasTwoCandidates() {

        assertThat(ClientTransport.class.isAssignableFrom(JdkHttpClientStreamTransport.class)).isFalse();
    }

    private CompletableFuture<Boolean> holdFeedOpen() {

        final CompletableFuture<Boolean> opened = new CompletableFuture<>();
        server.createContext("/", exchange -> {

            exchange.sendResponseHeaders(STATUS_OK, 0);

            try (OutputStream body = exchange.getResponseBody()) {

                body.write(CHANGED_EVENT.getBytes(StandardCharsets.UTF_8));
                body.flush();
                opened.complete(Boolean.TRUE);
                released.completeOnTimeout(Boolean.TRUE, FEED_HOLD.toMillis(), TimeUnit.MILLISECONDS).join();
            }
        });
        server.start();
        return opened;
    }

    private CompletableFuture<String> captureUpgrade() {

        final CompletableFuture<String> upgrade = new CompletableFuture<>();
        server.createContext("/", exchange -> {

            upgrade.complete(Objects.requireNonNullElse(exchange.getRequestHeaders().getFirst("Upgrade"), NO_UPGRADE));
            final byte[] bytes = CHANGED_EVENT.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(STATUS_OK, bytes.length);

            try (OutputStream body = exchange.getResponseBody()) {

                body.write(bytes);
            }
        });
        server.start();
        return upgrade;
    }
}
