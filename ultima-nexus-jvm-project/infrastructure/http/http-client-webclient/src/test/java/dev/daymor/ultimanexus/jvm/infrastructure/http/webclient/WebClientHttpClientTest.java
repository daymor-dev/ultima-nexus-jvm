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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Flow;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.reactive.ClientHttpConnector;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.discovery.BlockingServiceResolverAdapter;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ReactiveServiceResolverPort;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.RoundRobinInstanceSelector;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceUnavailableException;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.StaticServiceResolver;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpClientException;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpMethod;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpRequest;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpResponse;
import dev.daymor.ultimanexus.jvm.application.contract.http.ReactiveHttpClientPort;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link WebClientHttpClient}, driving the reactive WebClient
 * through a stubbed exchange function so no real server is needed.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class WebClientHttpClientTest {

    /** The logical service name. */
    private static final String SERVICE = "billing";

    /** The base URL the service resolves to. */
    private static final String BASE_URL = "https://billing.internal";

    /** The request path. */
    private static final String PATH = "/invoices";

    /** The label a call issued through the shared client is recorded under. */
    private static final String SHARED_LABEL = "shared ";

    /** The label a call issued through a service's own client is recorded under. */
    private static final String SERVICE_LABEL = "service ";

    /** The sample response payload. */
    private static final String PAYLOAD = "INV-1";

    @Test
    void shouldEmitMappedResponseWhenCallSucceeds() {

        final WebClient.Builder builder = WebClient.builder()
            .exchangeFunction(request -> Mono.just(ClientResponse.create(HttpStatus.OK)
                .header("Content-Type", MediaType.TEXT_PLAIN_VALUE)
                .body(PAYLOAD)
                .build()));
        final ReactiveHttpClientPort port = new WebClientHttpClient(builder, resolverFor(BASE_URL));

        final Flow.Publisher<HttpResponse<String>> result
            = port.send(HttpRequest.of(HttpMethod.POST, SERVICE, PATH, PAYLOAD), String.class);

        StepVerifier.create(JdkFlowAdapter.flowPublisherToFlux(result)).assertNext(response -> {

            assertThat(response.status()).isEqualTo(HttpStatus.OK.value());
            assertThat(response.body()).isEqualTo(PAYLOAD);
        }).verifyComplete();
    }

    @Test
    void shouldEmitEmptyBodyResponseWhenNoPayload() {

        final WebClient.Builder builder = WebClient.builder()
            .exchangeFunction(request -> Mono.just(ClientResponse.create(HttpStatus.NO_CONTENT).build()));
        final ReactiveHttpClientPort port = new WebClientHttpClient(builder, resolverFor(BASE_URL));

        final Flow.Publisher<HttpResponse<String>> result
            = port.send(HttpRequest.of(HttpMethod.DELETE, SERVICE, PATH, null), String.class);

        StepVerifier.create(JdkFlowAdapter.flowPublisherToFlux(result)).assertNext(response -> {

            assertThat(response.status()).isEqualTo(HttpStatus.NO_CONTENT.value());
            assertThat(response.body()).isNull();
        }).verifyComplete();
    }

    @Test
    void shouldSendToTheResolvedInstanceWhenTheServiceResolves() {

        final List<String> targets = new ArrayList<>();
        final WebClient.Builder builder = WebClient.builder().exchangeFunction(request -> {

            targets.add(request.url().toString());
            return Mono.just(ClientResponse.create(HttpStatus.NO_CONTENT).build());
        });
        final ReactiveHttpClientPort port = new WebClientHttpClient(builder, resolverFor(BASE_URL));

        StepVerifier
            .create(JdkFlowAdapter
                .flowPublisherToFlux(port.send(HttpRequest.of(HttpMethod.DELETE, SERVICE, PATH, null), String.class)))
            .expectNextCount(1)
            .verifyComplete();

        assertThat(targets).containsExactly(BASE_URL + PATH);
    }

    @Test
    void shouldResolveOnEveryCallSoInstanceChangesTakeEffect() {

        final String otherUrl = "https://billing-2.internal";
        final List<String> targets = new ArrayList<>();
        final WebClient.Builder builder = WebClient.builder().exchangeFunction(request -> {

            targets.add(request.url().toString());
            return Mono.just(ClientResponse.create(HttpStatus.NO_CONTENT).build());
        });
        final ReactiveHttpClientPort port = new WebClientHttpClient(builder, new BlockingServiceResolverAdapter(
            new StaticServiceResolver(Map.of(SERVICE, List.of(BASE_URL, otherUrl)), new RoundRobinInstanceSelector())));

        for (int call = 0; call < 2; call++) {

            StepVerifier
                .create(JdkFlowAdapter.flowPublisherToFlux(
                    port.send(HttpRequest.of(HttpMethod.DELETE, SERVICE, PATH, null), String.class)))
                .expectNextCount(1)
                .verifyComplete();
        }

        assertThat(targets).containsExactly(BASE_URL + PATH, otherUrl + PATH);
    }

    @Test
    void shouldSignalErrorWhenTheServiceCannotBeResolved() {

        final WebClient.Builder builder = WebClient.builder()
            .exchangeFunction(request -> Mono.just(ClientResponse.create(HttpStatus.NO_CONTENT).build()));
        final ReactiveHttpClientPort port = new WebClientHttpClient(builder,
            new BlockingServiceResolverAdapter(new StaticServiceResolver(Map.of(), new RoundRobinInstanceSelector())));

        StepVerifier
            .create(JdkFlowAdapter
                .flowPublisherToFlux(port.send(HttpRequest.of(HttpMethod.POST, SERVICE, PATH, PAYLOAD), String.class)))
            .expectError(ServiceUnavailableException.class)
            .verify();
    }

    @Test
    void shouldSignalHttpClientExceptionWhenDownstreamAnswersServerError() {

        final WebClient.Builder builder = WebClient.builder()
            .exchangeFunction(request -> Mono.just(ClientResponse.create(HttpStatus.SERVICE_UNAVAILABLE).build()));
        final ReactiveHttpClientPort port = new WebClientHttpClient(builder, resolverFor(BASE_URL));

        StepVerifier
            .create(JdkFlowAdapter
                .flowPublisherToFlux(port.send(HttpRequest.of(HttpMethod.POST, SERVICE, PATH, PAYLOAD), String.class)))
            .expectError(HttpClientException.class)
            .verify();
    }

    @Test
    void shouldSignalHttpClientExceptionWhenDownstreamRejectsRequest() {

        final WebClient.Builder builder = WebClient.builder()
            .exchangeFunction(request -> Mono.just(ClientResponse.create(HttpStatus.UNPROCESSABLE_CONTENT).build()));
        final ReactiveHttpClientPort port = new WebClientHttpClient(builder, resolverFor(BASE_URL));

        StepVerifier
            .create(JdkFlowAdapter
                .flowPublisherToFlux(port.send(HttpRequest.of(HttpMethod.PUT, SERVICE, PATH, PAYLOAD), String.class)))
            .expectError(HttpClientException.class)
            .verify();
    }

    @Test
    void shouldIssueCallThroughServiceBuilderWhenServiceHasOne() {

        final List<String> calls = new ArrayList<>();
        final WebClient.Builder shared = WebClient.builder().clientConnector(recordingConnector(SHARED_LABEL, calls));
        final ReactiveHttpClientPort port = new WebClientHttpClient(shared, resolverFor(BASE_URL),
            Map.of(SERVICE, WebClient.builder().clientConnector(recordingConnector(SERVICE_LABEL, calls))));

        StepVerifier
            .create(JdkFlowAdapter
                .flowPublisherToFlux(port.send(HttpRequest.of(HttpMethod.GET, SERVICE, PATH, null), String.class)))
            .expectError(HttpClientException.class)
            .verify();

        assertThat(calls).containsExactly(SERVICE_LABEL + BASE_URL + PATH);
    }

    @Test
    void shouldIssueCallThroughSharedClientWhenServiceHasNoBuilder() {

        final List<String> calls = new ArrayList<>();
        final WebClient.Builder shared = WebClient.builder().clientConnector(recordingConnector(SHARED_LABEL, calls));
        final ReactiveHttpClientPort port = new WebClientHttpClient(shared, resolverFor(BASE_URL),
            Map.of("shipping", WebClient.builder().clientConnector(recordingConnector(SERVICE_LABEL, calls))));

        StepVerifier
            .create(JdkFlowAdapter
                .flowPublisherToFlux(port.send(HttpRequest.of(HttpMethod.GET, SERVICE, PATH, null), String.class)))
            .expectError(HttpClientException.class)
            .verify();

        assertThat(calls).containsExactly(SHARED_LABEL + BASE_URL + PATH);
    }

    private static ClientHttpConnector recordingConnector(final String label, final List<String> calls) {

        return (method, uri, requestCallback) -> {

            calls.add(label + uri);
            return Mono.error(new IllegalStateException("recorded without connecting"));
        };
    }

    private static ReactiveServiceResolverPort resolverFor(final String baseUrl) {

        return new BlockingServiceResolverAdapter(
            new StaticServiceResolver(Map.of(SERVICE, List.of(baseUrl)), new RoundRobinInstanceSelector()));
    }
}
