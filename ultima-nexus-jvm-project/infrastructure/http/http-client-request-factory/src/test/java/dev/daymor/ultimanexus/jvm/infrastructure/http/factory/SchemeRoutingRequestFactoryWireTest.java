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

package dev.daymor.ultimanexus.jvm.infrastructure.http.factory;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.http.HttpMethod;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests proving, against a local HTTP/1.1 server, which HTTP version each
 * half of {@link SchemeRoutingRequestFactory} requests and that Spring Boot's
 * settings reach both halves, including through {@link RestClientBuilders}.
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
class SchemeRoutingRequestFactoryWireTest {

    /** The value recorded when a request carries no {@code Upgrade} header. */
    private static final String NO_UPGRADE = "none";

    /** The {@code Upgrade} token of the RFC 7540 cleartext HTTP/2 handshake. */
    private static final String H2C = "h2c";

    /** The path answered at once. */
    private static final String PROBE_PATH = "/probe";

    /** The path answered only after the read timeout elapsed. */
    private static final String SLOW_PATH = "/slow";

    /** The status every answer carries. */
    private static final int STATUS_OK = 200;

    /** The response length announcing an answer without a body. */
    private static final long NO_BODY = -1L;

    /** The read timeout configured through Spring Boot's settings. */
    private static final Duration READ_TIMEOUT = Duration.ofMillis(200);

    /** How long the slow path holds its answer back, well past the timeout. */
    private static final Duration SLOW_ANSWER_DELAY = Duration.ofSeconds(3);

    /** The {@code Upgrade} header of the last request the server received. */
    private final AtomicReference<String> upgradeHeader = new AtomicReference<>(NO_UPGRADE);

    /** Runs each exchange on its own thread so a held-back answer blocks nothing. */
    private ExecutorService executor;

    /** The local cleartext HTTP/1.1 server. */
    private HttpServer server;

    @BeforeEach
    void startServer() throws IOException {

        executor = Executors.newVirtualThreadPerTaskExecutor();
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext(PROBE_PATH, this::answer);
        server.createContext(SLOW_PATH, SchemeRoutingRequestFactoryWireTest::answerLate);
        server.setExecutor(executor);
        server.start();
    }

    @AfterEach
    void stopServer() {

        server.stop(0);
        executor.shutdownNow();
    }

    @Test
    void shouldRequestHttp11WhenRestClientCallsCleartextUri() {

        final RestClient client
            = RestClientBuilders.create(ClientHttpRequestFactoryBuilder.jdk(), HttpClientSettings.defaults(), List.of())
                .build();

        client.get().uri(uriOf(PROBE_PATH)).retrieve().toBodilessEntity();

        assertThat(upgradeHeader.get()).isEqualTo(NO_UPGRADE);
    }

    @Test
    void shouldKeepConfiguredHttp2WhenRequestIsCreatedThroughSecureFactory() throws IOException {

        final SchemeRoutingRequestFactory factory = routingFactory(HttpClientSettings.defaults());

        factory.secure().createRequest(uriOf(PROBE_PATH), HttpMethod.GET).execute().close();

        assertThat(upgradeHeader.get()).isEqualTo(H2C);
    }

    @Test
    void shouldApplyReadTimeoutWhenRestClientCallsCleartextUri() {

        final HttpClientSettings settings = HttpClientSettings.defaults().withReadTimeout(READ_TIMEOUT);
        final RestClient client
            = RestClientBuilders.create(ClientHttpRequestFactoryBuilder.jdk(), settings, List.of()).build();

        assertThatThrownBy(() -> client.get().uri(uriOf(SLOW_PATH)).retrieve().toBodilessEntity())
            .hasCauseInstanceOf(HttpTimeoutException.class);
    }

    @Test
    void shouldApplyReadTimeoutWhenRequestIsCreatedThroughSecureFactory() {

        final SchemeRoutingRequestFactory factory
            = routingFactory(HttpClientSettings.defaults().withReadTimeout(READ_TIMEOUT));

        assertThatThrownBy(() -> factory.secure().createRequest(uriOf(SLOW_PATH), HttpMethod.GET).execute())
            .isInstanceOf(HttpTimeoutException.class);
    }

    private static SchemeRoutingRequestFactory routingFactory(final HttpClientSettings settings) {

        return SchemeRoutingRequestFactory.withoutCleartextUpgrade(ClientHttpRequestFactoryBuilder.jdk(), settings)
            .orElseThrow();
    }

    private URI uriOf(final String path) {

        return URI.create("http://" + server.getAddress().getHostString() + ":" + server.getAddress().getPort() + path);
    }

    private void answer(final HttpExchange exchange) throws IOException {

        try (exchange) {

            upgradeHeader.set(Objects.requireNonNullElse(exchange.getRequestHeaders().getFirst("Upgrade"), NO_UPGRADE));
            exchange.sendResponseHeaders(STATUS_OK, NO_BODY);
        }
    }

    private static void answerLate(final HttpExchange exchange) throws IOException {

        try (exchange) {

            Thread.sleep(SLOW_ANSWER_DELAY);
            exchange.sendResponseHeaders(STATUS_OK, NO_BODY);
        } catch (final InterruptedException exception) {

            Thread.currentThread().interrupt();
        }
    }
}
