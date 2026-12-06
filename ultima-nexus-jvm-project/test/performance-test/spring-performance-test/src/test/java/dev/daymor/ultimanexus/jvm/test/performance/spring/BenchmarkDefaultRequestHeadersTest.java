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

package dev.daymor.ultimanexus.jvm.test.performance.spring;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.client.RestTestClient;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the client {@link AbstractSpringEndpointBenchmark} drives the
 * application with: every request carries the benchmark's default headers.
 *
 * <p>
 * A benchmark of a tenant-scoped entity names its tenant only through those
 * headers; a request without it is refused by the store, so the header must
 * reach the server on every request, the seeding included.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BenchmarkDefaultRequestHeadersTest {

    /** The header carrying the tenant in the probe. */
    private static final String TENANT_HEADER = "X-Tenant-Id";

    /** The path the probe requests. */
    private static final String PATH = "/notes";

    /** The response length telling the probe server to send no body. */
    private static final long NO_BODY = -1L;

    /** The tenant the probe binds. */
    private static final String TENANT = "bench-tenant";

    /** The header value the probe server last received, or {@code null}. */
    private final AtomicReference<String> received = new AtomicReference<>();

    /** The probe server recording the tenant header of each request. */
    private HttpServer server;

    @BeforeEach
    void startServer() throws IOException {

        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {

            received.set(exchange.getRequestHeaders().getFirst(TENANT_HEADER));
            exchange.sendResponseHeaders(HttpStatus.NO_CONTENT.value(), NO_BODY);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {

        server.stop(0);
    }

    @Test
    void shouldSendDefaultHeaderOnEveryRequestWhenBenchmarkDeclaresOne() {

        // Arrange
        final RestTestClient client
            = AbstractSpringEndpointBenchmark.boundClient(baseUrl(), Map.of(TENANT_HEADER, TENANT));

        // Act
        client.get().uri(PATH).exchange().expectStatus().isNoContent();

        // Assert
        assertThat(received.get()).isEqualTo(TENANT);
    }

    @Test
    void shouldSendNoTenantHeaderWhenBenchmarkDeclaresNone() {

        // Arrange
        final RestTestClient client = AbstractSpringEndpointBenchmark.boundClient(baseUrl(), Map.of());

        // Act
        client.get().uri(PATH).exchange().expectStatus().isNoContent();

        // Assert
        assertThat(received.get()).isNull();
    }

    private String baseUrl() {

        return "http://localhost:" + server.getAddress().getPort();
    }
}
