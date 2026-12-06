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

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientCodec;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientException;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientFile;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientMethod;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientPage;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientRequest;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link JdkHttpClientTransport}, driven against a loopback
 * {@link HttpServer} so the real JDK HTTP path — URI expansion, query building,
 * body encoding, and error mapping — is exercised end to end without any
 * external dependency.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JdkHttpClientTransportTest {

    /** Sample logical service name. */
    private static final String SERVICE = "companies";

    /** Sample path template with a placeholder. */
    private static final String BY_ID = "/companies/{id}";

    /** Sample id value bound into the path. */
    private static final String ID = "42";

    /** Sample OK status. */
    private static final int STATUS_OK = 200;

    /** Sample not-found status. */
    private static final int STATUS_NOT_FOUND = 404;

    /** Sample JSON response body. */
    private static final String COMPANY_JSON = "\"company\"";

    /** The uploaded file's sample bytes, as text. */
    private static final String FILE_BYTES = "file-bytes";

    /** The plain-text content type used by the file cases. */
    private static final String TEXT_PLAIN = "text/plain";

    /** The {@code Content-Type} header name. */
    private static final String CONTENT_TYPE_HEADER = "Content-Type";

    /** The value recorded when a request carries no {@code Upgrade} header. */
    private static final String NO_UPGRADE = "none";

    /** How long the slow loopback service holds its answer back at most. */
    private static final Duration SLOW_ANSWER = Duration.ofSeconds(5);

    /** The read timeout a slow service is called with. */
    private static final Duration READ_TIMEOUT = Duration.ofMillis(200);

    /** The path of a downloaded file. */
    private static final String FILE_PATH = "/files/1";

    /** The status of an answer with no content. */
    private static final int STATUS_NO_CONTENT = 204;

    /** The loopback server standing in for the downstream service. */
    private HttpServer server;

    /** The captured request URI path-and-query the server saw. */
    private final AtomicReference<String> capturedUri = new AtomicReference<>();

    /** The loopback server's base URL. */
    private String baseUrl;

    /** The client the transport under test calls through. */
    private HttpClient client;

    /** The transport under test, pointed at the loopback server. */
    private JdkHttpClientTransport transport;

    @BeforeEach
    void startServer() throws IOException {

        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        baseUrl = "http://localhost:" + server.getAddress().getPort();
        client = HttpClient.newHttpClient();
        transport = new JdkHttpClientTransport(client, new PassthroughCodec(), Map.of(SERVICE, baseUrl));
    }

    @AfterEach
    void stopServer() {

        transport.close();
        server.stop(0);
    }

    @Test
    void shouldTerminateClientWhenTransportIsClosed() {

        transport.close();

        assertThat(client.isTerminated()).isTrue();
    }

    @Test
    void shouldExpandPathAndQueryAndDecodeBodyWhenCallSucceeds() {

        respondWith(STATUS_OK, COMPANY_JSON);

        final ClientResponse response = transport.send(ClientRequest.builder(ClientMethod.GET, SERVICE, BY_ID)
            .pathVariable("id", ID)
            .queryParameter("expand", "departments")
            .responseType(String.class)
            .build());

        assertThat(response.status()).isEqualTo(STATUS_OK);
        assertThat(response.body()).isEqualTo(COMPANY_JSON);
        assertThat(capturedUri.get()).isEqualTo("/companies/42?expand=departments");
    }

    @Test
    void shouldRaiseNeutralExceptionCarryingStatusWhenResponseFails() {

        respondWith(STATUS_NOT_FOUND, "{}");

        assertThatThrownBy(() -> transport.send(ClientRequest.builder(ClientMethod.GET, SERVICE, BY_ID)
            .pathVariable("id", ID)
            .responseType(String.class)
            .build())).isInstanceOf(ClientException.class)
            .extracting(exception -> ((ClientException) exception).status())
            .isEqualTo(STATUS_NOT_FOUND);
    }

    @Test
    void shouldFailWhenServiceHasNoConfiguredBaseUrl() {

        try (JdkHttpClientTransport unconfigured
            = new JdkHttpClientTransport(HttpClient.newHttpClient(), new PassthroughCodec(), Map.of())) {

            assertThatThrownBy(() -> unconfigured.send(ClientRequest.builder(ClientMethod.GET, SERVICE, "/").build()))
                .isInstanceOf(ClientException.class)
                .hasMessageContaining(SERVICE);
        }
    }

    @Test
    void shouldSendFileAsMultipartFormDataWhenBodyIsClientFile() {

        final AtomicReference<String> contentType = new AtomicReference<>();
        final AtomicReference<String> requestBody = new AtomicReference<>();
        captureUpload(contentType, requestBody);

        final byte[] bytes = FILE_BYTES.getBytes(StandardCharsets.UTF_8);
        transport.send(ClientRequest.builder(ClientMethod.POST, SERVICE, "/files")
            .body(new ClientFile("report.txt", TEXT_PLAIN, new ByteArrayInputStream(bytes), bytes.length))
            .responseType(String.class)
            .build());

        assertThat(contentType.get()).as("sent as multipart/form-data").startsWith("multipart/form-data; boundary=");
        assertThat(requestBody.get()).as("frames the file part with its filename and content")
            .contains("name=\"file\"")
            .contains("filename=\"report.txt\"")
            .contains(FILE_BYTES);
    }

    @Test
    void shouldDecodeBinaryDownloadIntoClientFile() throws IOException {

        final byte[] bytes = "downloaded".getBytes(StandardCharsets.UTF_8);
        respondWithFile(bytes);

        final ClientResponse response = transport
            .send(ClientRequest.builder(ClientMethod.GET, SERVICE, FILE_PATH).responseType(ClientFile.class).build());

        assertThat(response.body()).isInstanceOf(ClientFile.class);

        try (ClientFile file = (ClientFile) response.body()) {

            assertThat(file.filename()).as("filename read off Content-Disposition").isEqualTo("out.txt");
            assertThat(file.content().readAllBytes()).as("streams the downloaded bytes").isEqualTo(bytes);
        }
    }

    // A record without a picture is answered 204 No Content; the download is then an empty file of size 0, which a
    // caller tells from a file of unknown size.
    @Test
    void shouldDecodeNoContentDownloadIntoEmptyClientFileOfSizeZero() throws IOException {

        server.createContext("/", exchange -> exchange.sendResponseHeaders(STATUS_NO_CONTENT, -1));
        server.start();

        final ClientResponse response = transport
            .send(ClientRequest.builder(ClientMethod.GET, SERVICE, FILE_PATH).responseType(ClientFile.class).build());

        try (ClientFile file = (ClientFile) response.body()) {

            assertThat(file.size()).as("nothing to read, known to be nothing").isZero();
            assertThat(file.content().readAllBytes()).isEmpty();
        }
    }

    @Test
    void shouldSendHttp11WithoutH2cUpgradeWhenBaseUrlIsCleartext() {

        final CompletableFuture<String> upgrade = captureUpgrade();

        transport.send(ClientRequest.builder(ClientMethod.GET, SERVICE, BY_ID)
            .pathVariable("id", ID)
            .responseType(String.class)
            .build());

        assertThat(upgrade).isCompletedWithValue(NO_UPGRADE);
    }

    @Test
    void shouldFailWithTimeoutWhenServiceAnswersSlowerThanItsReadTimeout() {

        final CompletableFuture<Boolean> release = new CompletableFuture<>();
        server.createContext("/", exchange -> {

            release.completeOnTimeout(Boolean.TRUE, SLOW_ANSWER.toMillis(), TimeUnit.MILLISECONDS).join();
            handle(exchange, STATUS_OK, COMPANY_JSON);
        });
        server.start();

        try (JdkHttpClientTransport slow = new JdkHttpClientTransport(
            Map.of(SERVICE, new JdkServiceEndpoint(baseUrl, HttpClient.newHttpClient(), READ_TIMEOUT)),
            new PassthroughCodec())) {

            assertThatThrownBy(() -> slow.send(ClientRequest.builder(ClientMethod.GET, SERVICE, BY_ID)
                .pathVariable("id", ID)
                .responseType(String.class)
                .build())).isInstanceOf(ClientException.class).hasCauseInstanceOf(HttpTimeoutException.class);
        } finally {

            release.complete(Boolean.TRUE);
        }
    }

    private CompletableFuture<String> captureUpgrade() {

        final CompletableFuture<String> upgrade = new CompletableFuture<>();
        server.createContext("/", exchange -> {

            upgrade.complete(Objects.requireNonNullElse(exchange.getRequestHeaders().getFirst("Upgrade"), NO_UPGRADE));
            handle(exchange, STATUS_OK, COMPANY_JSON);
        });
        server.start();
        return upgrade;
    }

    private void respondWith(final int status, final String body) {

        server.createContext("/", exchange -> handle(exchange, status, body));
        server.start();
    }

    private void handle(final HttpExchange exchange, final int status, final String body) throws IOException {

        capturedUri.set(exchange.getRequestURI().toString());
        final byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, bytes.length);

        try (OutputStream responseBody = exchange.getResponseBody()) {

            responseBody.write(bytes);
        }
    }

    private void captureUpload(final AtomicReference<String> contentType, final AtomicReference<String> requestBody) {

        server.createContext("/", exchange -> {

            contentType.set(exchange.getRequestHeaders().getFirst(CONTENT_TYPE_HEADER));

            try (InputStream request = exchange.getRequestBody()) {

                requestBody.set(new String(request.readAllBytes(), StandardCharsets.UTF_8));
            }
            handle(exchange, STATUS_OK, "\"file-id\"");
        });
        server.start();
    }

    private void respondWithFile(final byte[] bytes) {

        server.createContext("/", exchange -> {

            exchange.getResponseHeaders().add("Content-Disposition", "attachment; filename=\"out.txt\"");
            exchange.getResponseHeaders().add(CONTENT_TYPE_HEADER, TEXT_PLAIN);
            exchange.sendResponseHeaders(STATUS_OK, bytes.length);

            try (OutputStream responseBody = exchange.getResponseBody()) {

                responseBody.write(bytes);
            }
        });
        server.start();
    }

    /** A codec that treats the wire form as the raw string, for test isolation. */
    private static final class PassthroughCodec implements ClientCodec {

        @Override
        public String encode(final Object body) {

            return body.toString();
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T> @Nullable T decode(final String content, final Class<T> type) {

            if (type == String.class) {

                return (T) content;
            }
            return null;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <E> List<E> decodeList(final String content, final Class<E> elementType) {

            return (List<E>) List.of(content);
        }

        @Override
        public <E> ClientPage<E> decodePage(final String content, final Class<E> elementType) {

            return new ClientPage<>(List.of(), null);
        }
    }
}
