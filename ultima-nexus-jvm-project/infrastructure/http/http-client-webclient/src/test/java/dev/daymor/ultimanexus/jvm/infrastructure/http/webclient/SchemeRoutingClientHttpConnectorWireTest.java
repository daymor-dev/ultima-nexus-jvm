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

package dev.daymor.ultimanexus.jvm.infrastructure.http.webclient;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.http.client.reactive.ClientHttpConnectorBuilder;
import org.springframework.http.client.reactive.ClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests proving, against a local HTTP/1.1 server, which HTTP version each
 * half of {@link SchemeRoutingClientHttpConnector} requests.
 *
 * <p>
 * The JDK client announces an HTTP/2 attempt on a cleartext connection with an
 * {@code Upgrade: h2c} request header, so the header the server receives tells
 * which version the client asked for.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SchemeRoutingClientHttpConnectorWireTest {

    /** The value recorded when a request carries no {@code Upgrade} header. */
    private static final String NO_UPGRADE = "none";

    /** The {@code Upgrade} token of the RFC 7540 cleartext HTTP/2 handshake. */
    private static final String H2C = "h2c";

    /** The path answered at once. */
    private static final String PROBE_PATH = "/probe";

    /** The status every answer carries. */
    private static final int STATUS_OK = 200;

    /** The response length announcing an answer without a body. */
    private static final long NO_BODY = -1L;

    /** How long a test waits for the call to complete. */
    private static final Duration CALL_WAIT = Duration.ofSeconds(5);

    /** The {@code Upgrade} header of the last request the server received. */
    private final AtomicReference<String> upgradeHeader = new AtomicReference<>(NO_UPGRADE);

    /** Runs each exchange on its own thread. */
    private ExecutorService executor;

    /** The local cleartext HTTP/1.1 server. */
    private HttpServer server;

    @BeforeEach
    void startServer() throws IOException {

        executor = Executors.newVirtualThreadPerTaskExecutor();
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext(PROBE_PATH, this::answer);
        server.setExecutor(executor);
        server.start();
    }

    @AfterEach
    void stopServer() {

        server.stop(0);
        executor.shutdownNow();
    }

    @Test
    void shouldRequestHttp11WhenWebClientCallsCleartextUri() {

        final ClientHttpConnector connector
            = SchemeRoutingClientHttpConnector.create(ClientHttpConnectorBuilder.jdk(), HttpClientSettings.defaults());
        final WebClient client = WebClient.builder().clientConnector(connector).build();

        client.get().uri(probeUri()).retrieve().toBodilessEntity().block(CALL_WAIT);

        assertThat(upgradeHeader.get()).isEqualTo(NO_UPGRADE);
    }

    @Test
    void shouldKeepConfiguredHttp2WhenCallGoesThroughSecureConnector() {

        final ClientHttpConnector secure = SchemeRoutingClientHttpConnector
            .withoutCleartextUpgrade(ClientHttpConnectorBuilder.jdk(), HttpClientSettings.defaults())
            .orElseThrow()
            .secure();

        WebClient.builder()
            .clientConnector(secure)
            .build()
            .get()
            .uri(probeUri())
            .retrieve()
            .toBodilessEntity()
            .block(CALL_WAIT);

        assertThat(upgradeHeader.get()).isEqualTo(H2C);
    }

    private URI probeUri() {

        return URI
            .create("http://" + server.getAddress().getHostString() + ":" + server.getAddress().getPort() + PROBE_PATH);
    }

    private void answer(final HttpExchange exchange) throws IOException {

        try (exchange) {

            upgradeHeader.set(Objects.requireNonNullElse(exchange.getRequestHeaders().getFirst("Upgrade"), NO_UPGRADE));
            exchange.sendResponseHeaders(STATUS_OK, NO_BODY);
        }
    }
}
