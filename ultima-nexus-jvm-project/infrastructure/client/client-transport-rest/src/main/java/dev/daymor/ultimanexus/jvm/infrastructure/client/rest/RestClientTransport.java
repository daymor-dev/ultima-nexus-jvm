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

package dev.daymor.ultimanexus.jvm.infrastructure.client.rest;

import java.net.URI;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriBuilder;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientBodyDecoder;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientCodec;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientException;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientFile;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientMethod;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientProblemDetail;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientRequest;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientResponse;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientRetryAfter;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientTransport;

/**
 * {@link ClientTransport} backed by Spring's {@link RestClient}, for a
 * generated typed client used inside a Spring application.
 *
 * <p>
 * The default transport in the fullstack-monorepo topology. It resolves the
 * request's logical service to a base URL through the supplied service map,
 * binds the path variables into the path template and appends the query
 * parameters through a {@link UriBuilder}, issues the call with
 * {@link RestClient}, and maps the result back into the vendor-neutral
 * {@link ClientResponse}. A non-success status raises a
 * {@link RestClientResponseException} whose body is decoded into a
 * {@link ClientProblemDetail}; both are wrapped in a {@link ClientException} so
 * no Spring type leaks past the neutral contract. A {@link RestClient} is built
 * once per service and cached, so the per-service base URL is fixed at first
 * use. A service given a {@link RestClient.Builder} of its own — typically one
 * whose request factory carries that service's connect and read timeouts — has
 * its client built from that builder, used exactly as given, so whatever
 * customization it carries is what its calls go through.
 * </p>
 *
 * {@snippet :
 *
 * ClientTransport transport
 *     = new RestClientTransport(RestClient.builder(), Map.of("companies", "https://api.internal"));
 *
 * ClientResponse response = transport.send(ClientRequest.builder(ClientMethod.GET, "companies", "/{id}")
 *     .pathVariable("id", id)
 *     .responseType(CompanyResponse.class)
 *     .build());
 * }
 *
 * @author Malcolm Rozé
 * @see    ClientTransport
 * @since  0.9.0
 */
public final class RestClientTransport implements ClientTransport {

    /** Shared prefix for the neutral failure messages. */
    private static final String CALL_PREFIX = "Client call to service '";

    /** The builder a per-service {@link RestClient} is derived from. */
    private final RestClient.Builder builder;

    /** The codec response bodies are decoded through. */
    private final ClientCodec codec;

    /** Logical service name to base URL. */
    private final Map<String, String> serviceBaseUrls;

    /** The builder of each service given one of its own. */
    private final Map<String, RestClient.Builder> serviceBuilders;

    /** Per-service {@link RestClient} cache, built on first use. */
    private final Map<String, RestClient> clients = new ConcurrentHashMap<>();

    /**
     * Creates a transport over the given builder, codec, and service map.
     *
     * @param restClientBuilder the builder each per-service client is derived
     *                          from, never {@code null}.
     * @param codec             the codec response bodies are decoded through,
     *                          never {@code null}.
     * @param services          logical service name to base URL, never
     *                          {@code null}.
     */
    public RestClientTransport(
        final RestClient.Builder restClientBuilder, final ClientCodec codec, final Map<String, String> services) {

        this(restClientBuilder, codec, services, Map.of());
    }

    /**
     * Creates a transport over the given builders, codec, and service map,
     * building each listed service's client from its own builder.
     *
     * {@snippet :
     *
     * RestClient.Builder companies = RestClient.builder().requestFactory(new JdkClientHttpRequestFactory());
     *
     * ClientTransport transport = new RestClientTransport(RestClient.builder(), codec,
     *     Map.of("companies", "https://api.internal"), Map.of("companies", companies));
     * }
     *
     * @param restClientBuilder the builder a service without one of its own
     *                          derives its client from, never {@code null}.
     * @param codec             the codec response bodies are decoded through,
     *                          never {@code null}.
     * @param services          logical service name to base URL, never
     *                          {@code null}.
     * @param serviceBuilders   the builder of each service that needs
     *                          settings of its own, keyed by logical service
     *                          name, never {@code null}.
     */
    public RestClientTransport(
        final RestClient.Builder restClientBuilder, final ClientCodec codec, final Map<String, String> services,
        final Map<String, RestClient.Builder> serviceBuilders) {

        this.builder = restClientBuilder;
        this.codec = codec;
        this.serviceBaseUrls = Map.copyOf(services);
        this.serviceBuilders = Map.copyOf(serviceBuilders);
    }

    @Override
    public ClientResponse send(final ClientRequest request) {

        final RestClient client = clientFor(request.service());

        try {

            if (ClientFile.class.equals(request.responseType())) {

                return download(client, request);
            }
            final ResponseEntity<String> entity = exchange(client, request);
            final @Nullable Object decoded = ClientBodyDecoder.decode(codec, request, entity.getBody());
            return new ClientResponse(entity.getStatusCode().value(), headersOf(entity), decoded);
        } catch (final RestClientResponseException exception) {

            throw new ClientException(messageFor(request, exception.getStatusCode().value()),
                exception.getStatusCode().value(),
                ClientProblemDetail.decode(codec, exception.getResponseBodyAsString()), retryAfterOf(exception));
        } catch (final RestClientException exception) {

            throw new ClientException(transportMessageFor(request), exception);
        }
    }

    // The ClientFile request body is the caller's stream to close, not the transport's.
    @SuppressWarnings("PMD.CloseResource")
    private ResponseEntity<String> exchange(final RestClient client, final ClientRequest request) {

        final RestClient.RequestBodySpec spec
            = client.method(methodOf(request.method())).uri(uriBuilder -> buildUri(uriBuilder, request));
        request.headers().forEach(spec::header);
        final @Nullable Object body = request.body();

        if (body instanceof final ClientFile file) {

            spec.contentType(MediaType.MULTIPART_FORM_DATA).body(RestClientFiles.multipartBody(file));
        } else if (body != null) {

            spec.contentType(MediaType.APPLICATION_JSON).body(codec.encode(body));
        }
        return spec.retrieve().toEntity(String.class);
    }

    private ClientResponse download(final RestClient client, final ClientRequest request) {

        final ResponseEntity<byte[]> entity = client.method(methodOf(request.method()))
            .uri(uriBuilder -> buildUri(uriBuilder, request))
            .headers(headers -> request.headers().forEach(headers::add))
            .retrieve()
            .toEntity(byte[].class);
        return new ClientResponse(entity.getStatusCode().value(), headersOf(entity), RestClientFiles.fileOf(entity));
    }

    private static URI buildUri(final UriBuilder uriBuilder, final ClientRequest request) {

        uriBuilder.path(request.pathTemplate());
        request.queryParameters().forEach((name, values) -> uriBuilder.queryParam(name, values.toArray()));
        return uriBuilder.build(new LinkedHashMap<>(request.pathVariables()));
    }

    private RestClient clientFor(final String service) {

        return clients.computeIfAbsent(service, this::buildClient);
    }

    private RestClient buildClient(final String service) {

        final String baseUrl = serviceBaseUrls.get(service);

        if (baseUrl == null) {

            throw new ClientException("No base URL configured for client service '"
                + service
                + "' (set ultima-nexus.client.services."
                + service
                + ".base-url)", new IllegalStateException(service));
        }
        return serviceBuilders.getOrDefault(service, builder).clone().baseUrl(baseUrl).build();
    }

    private static @Nullable Duration retryAfterOf(final RestClientResponseException exception) {

        final @Nullable HttpHeaders headers = exception.getResponseHeaders();

        if (headers == null) {

            return null;
        }
        return ClientRetryAfter.parse(headers.getFirst(HttpHeaders.RETRY_AFTER));
    }

    private static String messageFor(final ClientRequest request, final int status) {

        return CALL_PREFIX + request.service() + "' failed with status " + status;
    }

    private static String transportMessageFor(final ClientRequest request) {

        return CALL_PREFIX + request.service() + "' at '" + request.pathTemplate() + "' failed";
    }

    private static HttpMethod methodOf(final ClientMethod method) {

        return HttpMethod.valueOf(method.name());
    }

    private static Map<String, String> headersOf(final ResponseEntity<?> entity) {

        final Map<String, String> headers = new LinkedHashMap<>();
        entity.getHeaders().forEach((name, values) -> {

            if (!values.isEmpty()) {

                headers.put(name, values.getFirst());
            }
        });
        return headers;
    }
}
