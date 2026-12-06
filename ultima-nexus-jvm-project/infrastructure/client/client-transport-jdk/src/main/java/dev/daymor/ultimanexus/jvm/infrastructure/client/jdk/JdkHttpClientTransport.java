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
import java.io.InputStream;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientBodyDecoder;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientCodec;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientException;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientFile;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientProblemDetail;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientRequest;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientResponse;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientRetryAfter;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientTransport;

/**
 * {@link ClientTransport} backed by the JDK {@link HttpClient}, for a generated
 * typed client used outside a Spring application.
 *
 * <p>
 * The transport in the standalone / multi-repo topology: it depends only on the
 * JDK and a pluggable {@link ClientCodec} — no Spring, no pinned JSON library —
 * so a generated client can be dropped into a plain Java consumer pointed at a
 * remote backend with whatever JSON stack the consumer already uses. It resolves
 * the request's logical service to a base URL through the supplied service map,
 * substitutes and URL-encodes the path variables into the path template, appends
 * the query parameters, encodes the body through the codec, sends the call with
 * {@link HttpClient}, and decodes a success body into the requested type. A
 * non-success status is decoded — when the body is a problem document — into a
 * {@link ClientProblemDetail}, and both are wrapped in a {@link ClientException}
 * so no HTTP-library or serializer type leaks past the neutral contract.
 * </p>
 *
 * <p>
 * A call to an {@code http://} base URL is sent over HTTP/1.1 whatever version
 * the client prefers, so a client built with {@link HttpClient#newHttpClient()}
 * — which prefers HTTP/2 — never attempts the deprecated cleartext
 * {@code h2c} upgrade that many servers and proxies refuse. An
 * {@code https://} call keeps the client's version, negotiated through ALPN.
 * A live frontend's change feed is opened by the peer
 * {@link JdkHttpClientStreamTransport}.
 * </p>
 *
 * <p>
 * Each service can be given a {@link JdkServiceEndpoint} of its own, whose
 * client carries the service's connect timeout and whose read timeout bounds
 * every request/response call to it.
 * </p>
 *
 * <p>
 * The transport owns the clients its endpoints carry: {@link #close()} closes
 * each of them once, letting the calls in flight finish first, so a client's
 * selector thread and connections do not outlive the application that created
 * it.
 * </p>
 *
 * {@snippet :
 *
 * ClientTransport transport
 *     = new JdkHttpClientTransport(HttpClient.newHttpClient(), codec, Map.of("companies", "https://api.example.com"));
 *
 * ClientResponse response = transport.send(ClientRequest.builder(ClientMethod.GET, "companies", "/{id}")
 *     .pathVariable("id", id)
 *     .responseType(CompanyResponse.class)
 *     .build());
 * }
 *
 * @author Malcolm Rozé
 * @see    ClientTransport
 * @see    ClientCodec
 * @since  0.9.0
 */
public final class JdkHttpClientTransport implements ClientTransport, AutoCloseable {

    /** The {@code Content-Type} header name. */
    private static final String CONTENT_TYPE = "Content-Type";

    /** The JSON media type sent for a request body. */
    private static final String APPLICATION_JSON = "application/json";

    /** Shared prefix for the neutral failure messages. */
    private static final String CALL_PREFIX = "Client call to service '";

    /** The lowest 2xx status code (inclusive). */
    private static final int SUCCESS_LOWEST = 200;

    /** The lowest 3xx status code (exclusive upper bound for success). */
    private static final int SUCCESS_UPPER_EXCLUSIVE = 300;

    /** The pluggable codec for request / response bodies. */
    private final ClientCodec codec;

    /** Logical service name to where it answers and how it is called. */
    private final JdkServiceEndpoints endpoints;

    /**
     * Creates a transport over the given client, codec, and service map,
     * sending every service's calls through the one client with no read
     * timeout of its own.
     *
     * @param httpClient the JDK HTTP client, never {@code null}.
     * @param codec      the body codec, never {@code null}.
     * @param services   logical service name to base URL, never {@code null}.
     */
    public JdkHttpClientTransport(
        final HttpClient httpClient, final ClientCodec codec, final Map<String, String> services) {

        this(services.entrySet()
            .stream()
            .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey,
                entry -> new JdkServiceEndpoint(entry.getValue(), httpClient, null))),
            codec);
    }

    /**
     * Creates a transport over the given per-service endpoints and codec.
     *
     * {@snippet :
     *
     * HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build();
     *
     * JdkServiceEndpoint companies = new JdkServiceEndpoint("https://api.example.com", client, Duration.ofSeconds(5));
     *
     * ClientTransport transport = new JdkHttpClientTransport(Map.of("companies", companies), codec);
     * }
     *
     * @param endpoints logical service name to where it answers and how it is
     *                  called, never {@code null}.
     * @param codec     the body codec, never {@code null}.
     */
    public JdkHttpClientTransport(final Map<String, JdkServiceEndpoint> endpoints, final ClientCodec codec) {

        this.endpoints = new JdkServiceEndpoints(endpoints);
        this.codec = Objects.requireNonNull(codec, "codec");
    }

    @Override
    public ClientResponse send(final ClientRequest request) {

        final JdkServiceEndpoint endpoint = endpoints.endpointFor(request.service());
        final HttpRequest httpRequest = buildRequest(endpoint, request);

        try {

            if (ClientFile.class.equals(request.responseType())) {

                return download(endpoint.httpClient(), request, httpRequest);
            }
            final HttpResponse<String> response
                = endpoint.httpClient().send(httpRequest, HttpResponse.BodyHandlers.ofString());
            return handle(request, response);
        } catch (final IOException exception) {

            throw new ClientException(transportMessageFor(request), exception);
        } catch (final InterruptedException exception) {

            Thread.currentThread().interrupt();
            throw new ClientException(transportMessageFor(request), exception);
        }
    }

    /**
     * Closes every client the endpoints carry, once each, after the calls in
     * flight complete.
     *
     * {@snippet :
     *
     * try (JdkHttpClientTransport transport = new JdkHttpClientTransport(endpoints, codec)) {
     *
     *     transport.send(request);
     * }
     * }
     */
    @Override
    public void close() {

        endpoints.clients().forEach(HttpClient::close);
    }

    private
        ClientResponse download(final HttpClient httpClient, final ClientRequest request, final HttpRequest httpRequest)
            throws IOException, InterruptedException {

        final HttpResponse<InputStream> response
            = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofInputStream());
        final int status = response.statusCode();

        if (status >= SUCCESS_LOWEST && status < SUCCESS_UPPER_EXCLUSIVE) {

            return new ClientResponse(status, headersOf(response), JdkHttpFiles.fileOf(response));
        }
        throw new ClientException(messageFor(request, status), status, null, retryAfterOf(response));
    }

    private ClientResponse handle(final ClientRequest request, final HttpResponse<String> response) {

        final int status = response.statusCode();

        if (status >= SUCCESS_LOWEST && status < SUCCESS_UPPER_EXCLUSIVE) {

            return new ClientResponse(status, headersOf(response),
                ClientBodyDecoder.decode(codec, request, response.body()));
        }
        throw new ClientException(messageFor(request, status), status,
            ClientProblemDetail.decode(codec, response.body()), retryAfterOf(response));
    }

    private static @Nullable Duration retryAfterOf(final HttpResponse<?> response) {

        return ClientRetryAfter.parse(response.headers().firstValue("Retry-After").orElse(null));
    }

    private HttpRequest buildRequest(final JdkServiceEndpoint endpoint, final ClientRequest request) {

        final HttpRequest.Builder builder = JdkServiceEndpoints.requestTo(JdkRequestUris.uriFor(endpoint, request));
        final @Nullable Duration readTimeout = endpoint.readTimeout();

        if (readTimeout != null) {

            builder.timeout(readTimeout);
        }
        request.headers().forEach(builder::header);
        final @Nullable Object body = request.body();

        if (body instanceof final ClientFile file) {

            builder.header(CONTENT_TYPE, JdkHttpFiles.multipartContentType());
            return builder.method(request.method().name(), JdkHttpFiles.multipartBody(file)).build();
        }

        if (body != null) {

            builder.header(CONTENT_TYPE, APPLICATION_JSON);
        }
        return builder.method(request.method().name(), bodyPublisher(body)).build();
    }

    private HttpRequest.BodyPublisher bodyPublisher(final @Nullable Object body) {

        if (body == null) {

            return HttpRequest.BodyPublishers.noBody();
        }
        return HttpRequest.BodyPublishers.ofString(codec.encode(body));
    }

    private static String messageFor(final ClientRequest request, final int status) {

        return CALL_PREFIX + request.service() + "' failed with status " + status;
    }

    private static String transportMessageFor(final ClientRequest request) {

        return CALL_PREFIX + request.service() + "' at '" + request.pathTemplate() + "' failed";
    }

    private static Map<String, String> headersOf(final HttpResponse<?> response) {

        final Map<String, String> headers = new LinkedHashMap<>();
        response.headers().map().forEach((name, values) -> {

            if (!values.isEmpty()) {

                headers.put(name, values.getFirst());
            }
        });
        return headers;
    }
}
