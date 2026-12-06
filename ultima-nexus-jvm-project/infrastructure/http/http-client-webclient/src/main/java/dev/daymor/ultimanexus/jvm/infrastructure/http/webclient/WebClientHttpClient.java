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

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Flow;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.discovery.ReactiveServiceResolverPort;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceInstance;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpClientException;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpMethod;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpRequest;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpResponse;
import dev.daymor.ultimanexus.jvm.application.contract.http.ReactiveHttpClientPort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

// Vendor type-name collision: the framework's HttpMethod is imported; Spring's
// org.springframework.http.HttpMethod is referenced by FQN in methodOf(...).

/**
 * {@link ReactiveHttpClientPort} backed by Spring's reactive
 * {@link WebClient}.
 *
 * <p>
 * The default reactive outbound HTTP backend. It resolves the request's
 * logical service to a live instance through the active
 * {@link ReactiveServiceResolverPort}, issues the call with {@link WebClient},
 * and maps the result back into the vendor-neutral {@link HttpResponse}. The
 * Reactor {@link Mono} the WebClient produces is bridged to a
 * {@link Flow.Publisher} at the boundary with
 * {@code ReactorFlow.toFlow}, so no Reactor type reaches
 * the application's reactive ports.
 * </p>
 *
 * <p>
 * The resolution is composed <em>into</em> the request chain rather than
 * performed before it. A dynamic discovery backend answers over the network,
 * so resolving up front would put that round trip on the thread assembling
 * the chain — typically an event loop — and would run it even for a
 * publisher nobody ever subscribes to.
 * </p>
 *
 * <p>
 * The resolved base URL is applied per call rather than baked into a cached
 * per-service client: the live instances change while the application runs,
 * so capturing one address at first use would keep sending to an instance
 * that had gone and would pin every call to it, defeating load-balancing.
 * </p>
 *
 * <p>
 * A service given a builder of its own — typically the shared builder on a
 * connector carrying that service's connect and read timeouts — gets a
 * dedicated client built from it at construction; every other service shares
 * the client derived from the shared builder.
 * </p>
 *
 * <p>
 * Only failures of the exchange itself are translated into an
 * {@link HttpClientException} — a transport error or a response with a
 * non-success status, exactly as the blocking {@code HttpClientPort} reports
 * them, so a downstream refusal fails the write instead of passing for a
 * success. A failure to resolve the service surfaces
 * unchanged, because "no instance is registered" and "the call to an
 * instance failed" are different problems with different fixes, and
 * flattening them into one type would hide which occurred.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveHttpClientPort port = new WebClientHttpClient(WebClient.builder(), resolver);
 *
 * Flow.Publisher<HttpResponse<Invoice>> response
 *     = port.send(HttpRequest.of(HttpMethod.POST, "billing", "/invoices", invoice), Invoice.class);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveHttpClientPort
 * @see    ReactiveServiceResolverPort
 * @since  0.9.0
 */
public final class WebClientHttpClient implements ReactiveHttpClientPort {

    /** The client a call to a service without a builder of its own is issued through. */
    private final WebClient client;

    /** The dedicated client of each service given a builder of its own. */
    private final Map<String, WebClient> serviceClients;

    /** Resolves a logical service name to the instance to call. */
    private final ReactiveServiceResolverPort resolver;

    /**
     * Creates a backend over the given builder and service resolver.
     *
     * @param webClientBuilder the builder the shared client is derived from,
     *                         never {@code null}.
     * @param serviceResolver  resolves a logical service name to a live
     *                         instance, never {@code null}.
     */
    public WebClientHttpClient(
        final WebClient.Builder webClientBuilder, final ReactiveServiceResolverPort serviceResolver) {

        this(webClientBuilder, serviceResolver, Map.of());
    }

    /**
     * Creates a backend over the given builder and service resolver, issuing
     * each listed service's calls through a client built from that service's
     * own builder.
     *
     * {@snippet :
     *
     * WebClient.Builder shared = WebClientBuilders.create(sharedConnector, customizers);
     *
     * WebClient.Builder billing = WebClientBuilders.create(billingConnector, customizers);
     *
     * ReactiveHttpClientPort port = new WebClientHttpClient(shared, resolver, Map.of("billing", billing));
     * }
     *
     * @param webClientBuilder the builder a service without one of its own is
     *                         called through, never {@code null}.
     * @param serviceResolver  resolves a logical service name to a live
     *                         instance, never {@code null}.
     * @param serviceBuilders  the builder of each service that needs settings
     *                         of its own, keyed by logical service name, never
     *                         {@code null}.
     */
    public WebClientHttpClient(
        final WebClient.Builder webClientBuilder, final ReactiveServiceResolverPort serviceResolver,
        final Map<String, WebClient.Builder> serviceBuilders) {

        Objects.requireNonNull(webClientBuilder, "webClientBuilder");
        Objects.requireNonNull(serviceBuilders, "serviceBuilders");
        this.resolver = Objects.requireNonNull(serviceResolver, "serviceResolver");
        this.client = webClientBuilder.clone().build();
        this.serviceClients = serviceBuilders.entrySet()
            .stream()
            .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, entry -> entry.getValue().clone().build()));
    }

    @Override
    public <T> Flow.Publisher<HttpResponse<T>> send(final HttpRequest request, final Class<T> responseType) {

        final Mono<HttpResponse<T>> response
            = Mono.from(ReactorFlow.toFlux(resolver.resolve(request.service())))
                .flatMap(instance -> exchange(instance, request, responseType).onErrorMap(
                    WebClientHttpClient::isTransportFailure,
                    throwable -> new HttpClientException(
                        "HTTP call to service '" + request.service() + "' at '" + request.path() + "' failed",
                        throwable)));
        return ReactorFlow.toFlow(response);
    }

    private static boolean isTransportFailure(final Throwable throwable) {

        return !(throwable instanceof HttpClientException);
    }

    private <T> Mono<HttpResponse<T>> exchange(
        final ServiceInstance instance, final HttpRequest request, final Class<T> responseType) {

        final WebClient.RequestBodySpec spec = serviceClients.getOrDefault(request.service(), client)
            .method(methodOf(request.method()))
            .uri(instance.baseUrl() + request.path());
        request.headers().forEach(spec::header);
        final @Nullable Object body = request.body();

        if (body != null) {

            spec.bodyValue(body);
        }

        return spec.retrieve()
            .toEntity(responseType)
            .map(entity -> new HttpResponse<>(entity.getStatusCode().value(), entity.getBody(), headersOf(entity)));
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
