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

package dev.daymor.ultimanexus.jvm.infrastructure.http.rest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceInstance;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceResolverPort;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpClientException;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpClientPort;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpMethod;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpRequest;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpResponse;

// Vendor type-name collision: the framework's HttpMethod is imported; Spring's
// org.springframework.http.HttpMethod is referenced by FQN in methodOf(...).

/**
 * {@link HttpClientPort} backed by Spring's {@link RestClient}.
 *
 * <p>
 * The default outbound HTTP backend. It resolves the request's logical
 * service to a live instance through the active {@link ServiceResolverPort},
 * issues the call with {@link RestClient}, and maps the result back into the
 * vendor-neutral {@link HttpResponse} — translating any
 * {@link RestClientException} into an {@link HttpClientException} so the
 * neutral contract never leaks a Spring type.
 * </p>
 *
 * <p>
 * Resolution happens per request, and the resolved base URL is applied to
 * the individual call rather than baked into a cached per-service client.
 * With a dynamic discovery backend the set of live instances changes while
 * the application runs, so a client that captured one instance's address at
 * first use would keep sending to it after it had gone — and would defeat
 * load-balancing entirely by pinning every call to whichever instance
 * happened to be chosen first. The {@link RestClient}s themselves are built
 * once, so per-request resolution costs a URI join rather than a new client.
 * </p>
 *
 * <p>
 * A service given a {@link RestClient.Builder} of its own — typically one whose
 * request factory carries that service's connect and read timeouts — gets a
 * dedicated client built from it at construction; every other service shares
 * the client derived from the shared builder. Each builder is used exactly as
 * given, so whatever customization it carries — a mock server bound for a
 * test, an interceptor, a different request factory — is what its calls go
 * through.
 * </p>
 *
 * {@snippet :
 *
 * HttpClientPort port = new RestClientHttpClient(RestClient.builder(), resolver);
 *
 * HttpResponse<Invoice> response
 *     = port.send(HttpRequest.of(HttpMethod.POST, "billing", "/invoices", invoice), Invoice.class);
 * }
 *
 * @author Malcolm Rozé
 * @see    HttpClientPort
 * @see    ServiceResolverPort
 * @since  0.9.0
 */
public final class RestClientHttpClient implements HttpClientPort {

    /** The client a call to a service without a builder of its own is issued through. */
    private final RestClient client;

    /** The dedicated client of each service given a builder of its own. */
    private final Map<String, RestClient> serviceClients;

    /** Resolves a logical service name to the instance to call. */
    private final ServiceResolverPort resolver;

    /**
     * Creates a backend over the given builder and service resolver.
     *
     * @param restClientBuilder the builder the shared client is derived
     *                          from, never {@code null}.
     * @param serviceResolver   resolves a logical service name to a live
     *                          instance, never {@code null}.
     */
    public RestClientHttpClient(final RestClient.Builder restClientBuilder, final ServiceResolverPort serviceResolver) {

        this(restClientBuilder, serviceResolver, Map.of());
    }

    /**
     * Creates a backend over the given builders and service resolver, issuing
     * each listed service's calls through a client built from its own
     * builder.
     *
     * {@snippet :
     *
     * RestClient.Builder billing = RestClient.builder().requestFactory(new JdkClientHttpRequestFactory());
     *
     * HttpClientPort port = new RestClientHttpClient(RestClient.builder(), resolver, Map.of("billing", billing));
     * }
     *
     * @param restClientBuilder the builder the shared client is derived
     *                          from, never {@code null}.
     * @param serviceResolver   resolves a logical service name to a live
     *                          instance, never {@code null}.
     * @param serviceBuilders   the builder of each service that needs
     *                          settings of its own, keyed by logical service
     *                          name, never {@code null}.
     */
    public RestClientHttpClient(
        final RestClient.Builder restClientBuilder, final ServiceResolverPort serviceResolver,
        final Map<String, RestClient.Builder> serviceBuilders) {

        Objects.requireNonNull(restClientBuilder, "restClientBuilder");
        Objects.requireNonNull(serviceBuilders, "serviceBuilders");
        this.resolver = Objects.requireNonNull(serviceResolver, "serviceResolver");
        this.client = restClientBuilder.clone().build();
        this.serviceClients = serviceBuilders.entrySet()
            .stream()
            .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, entry -> entry.getValue().build()));
    }

    @Override
    public <T> HttpResponse<T> send(final HttpRequest request, final Class<T> responseType) {

        final ServiceInstance instance = resolver.resolve(request.service());

        try {

            final ResponseEntity<T> entity = exchange(instance, request, responseType);
            return new HttpResponse<>(entity.getStatusCode().value(), entity.getBody(), headersOf(entity));
        } catch (final RestClientException exception) {

            throw new HttpClientException(
                "HTTP call to service '" + request.service() + "' at '" + request.path() + "' failed", exception);
        }
    }

    private <T> ResponseEntity<T> exchange(
        final ServiceInstance instance, final HttpRequest request, final Class<T> responseType) {

        final RestClient.RequestBodySpec spec = serviceClients.getOrDefault(request.service(), client)
            .method(methodOf(request.method()))
            .uri(instance.baseUrl() + request.path());
        request.headers().forEach(spec::header);
        final @Nullable Object body = request.body();

        if (body != null) {

            spec.body(body);
        }

        return spec.retrieve().toEntity(responseType);
    }

    private static org.springframework.http.HttpMethod methodOf(final HttpMethod method) {

        return org.springframework.http.HttpMethod.valueOf(method.name());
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
