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

import java.io.IOException;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import dev.daymor.ultimanexus.jvm.application.contract.discovery.RoundRobinInstanceSelector;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceResolverPort;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceUnavailableException;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.StaticServiceResolver;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpClientException;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpMethod;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpRequest;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

/**
 * Unit tests for {@link RestClientHttpClient}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class RestClientHttpClientTest {

    /** Sample logical service name. */
    private static final String SERVICE = "billing";

    /** Sample service base URL. */
    private static final String BASE_URL = "https://billing.internal";

    /** Sample request path. */
    private static final String PATH = "/invoices";

    /** The label a call issued through the shared client is recorded under. */
    private static final String SHARED_LABEL = "shared ";

    /** The label a call issued through a service's own client is recorded under. */
    private static final String SERVICE_LABEL = "service ";

    /** The builder each per-service client is derived from. */
    @Mock
    private RestClient.Builder builder;

    /** The per-service client the builder produces. */
    @Mock
    private RestClient restClient;

    /** The request spec the client's method call returns. */
    @Mock
    private RestClient.RequestBodyUriSpec requestSpec;

    /** The response spec the request's retrieve call returns. */
    @Mock
    private RestClient.ResponseSpec responseSpec;

    @Test
    void shouldReturnNeutralResponseWhenCallSucceeds() {

        final String created = "invoice-1";
        stubChain(PATH);
        given(responseSpec.toEntity(String.class)).willReturn(ResponseEntity.status(HttpStatus.CREATED).body(created));

        final RestClientHttpClient client = new RestClientHttpClient(builder, resolverFor(BASE_URL));
        final HttpResponse<String> response
            = client.send(HttpRequest.of(HttpMethod.POST, SERVICE, PATH, created), String.class);

        assertThat(response.status()).isEqualTo(HttpStatus.CREATED.value());
        assertThat(response.body()).isEqualTo(created);
    }

    @Test
    void shouldOmitBodyWhenRequestCarriesNone() {

        final String path = PATH + "/1";
        stubChain(path);
        given(responseSpec.toEntity(Void.class)).willReturn(ResponseEntity.noContent().build());

        final RestClientHttpClient client = new RestClientHttpClient(builder, resolverFor(BASE_URL));
        client.send(HttpRequest.of(HttpMethod.DELETE, SERVICE, path, null), Void.class);

        then(requestSpec).should(never()).body(any());
    }

    @Test
    void shouldTranslateRestClientFailureToNeutralException() {

        stubChain(PATH);
        given(responseSpec.toEntity(String.class)).willThrow(new RestClientException("connect timeout"));

        final RestClientHttpClient client = new RestClientHttpClient(builder, resolverFor(BASE_URL));

        assertThatThrownBy(() -> client.send(HttpRequest.of(HttpMethod.POST, SERVICE, PATH, "x"), String.class))
            .isInstanceOf(HttpClientException.class)
            .hasMessageContaining(SERVICE)
            .hasMessageContaining(PATH)
            .hasCauseInstanceOf(RestClientException.class);
    }

    @Test
    void shouldFailWhenServiceHasNoConfiguredBaseUrl() {

        given(builder.clone()).willReturn(builder);
        given(builder.build()).willReturn(restClient);
        final RestClientHttpClient client
            = new RestClientHttpClient(builder, new StaticServiceResolver(Map.of(), new RoundRobinInstanceSelector()));

        assertThatThrownBy(() -> client.send(HttpRequest.of(HttpMethod.POST, SERVICE, PATH, "x"), String.class))
            .isInstanceOf(ServiceUnavailableException.class)
            .hasMessageContaining(SERVICE);
    }

    @Test
    void shouldResolveOnEveryCallSoInstanceChangesTakeEffect() {

        final String otherUrl = "https://billing-2.internal";
        stubChain(PATH);
        given(requestSpec.uri(otherUrl + PATH)).willReturn(requestSpec);
        given(responseSpec.toEntity(String.class)).willReturn(ResponseEntity.ok("ok"));
        final ServiceResolverPort resolver
            = new StaticServiceResolver(Map.of(SERVICE, List.of(BASE_URL, otherUrl)), new RoundRobinInstanceSelector());
        final RestClientHttpClient client = new RestClientHttpClient(builder, resolver);

        client.send(HttpRequest.of(HttpMethod.POST, SERVICE, PATH, "x"), String.class);
        client.send(HttpRequest.of(HttpMethod.POST, SERVICE, PATH, "x"), String.class);

        then(requestSpec).should().uri(BASE_URL + PATH);
        then(requestSpec).should().uri(otherUrl + PATH);
    }

    @Test
    void shouldIssueCallThroughServiceBuilderWhenServiceHasOne() {

        final RestClient.Builder shared = RestClient.builder().requestFactory(failingFactory(SHARED_LABEL));
        final RestClientHttpClient client = new RestClientHttpClient(shared, resolverFor(BASE_URL),
            Map.of(SERVICE, RestClient.builder().requestFactory(failingFactory(SERVICE_LABEL))));

        assertThatThrownBy(() -> client.send(HttpRequest.of(HttpMethod.GET, SERVICE, PATH, null), String.class))
            .hasRootCauseMessage(SERVICE_LABEL + BASE_URL + PATH);
    }

    @Test
    void shouldIssueCallThroughSharedClientWhenServiceHasNoBuilder() {

        final RestClient.Builder shared = RestClient.builder().requestFactory(failingFactory(SHARED_LABEL));
        final RestClientHttpClient client = new RestClientHttpClient(shared, resolverFor(BASE_URL),
            Map.of("shipping", RestClient.builder().requestFactory(failingFactory(SERVICE_LABEL))));

        assertThatThrownBy(() -> client.send(HttpRequest.of(HttpMethod.GET, SERVICE, PATH, null), String.class))
            .hasRootCauseMessage(SHARED_LABEL + BASE_URL + PATH);
    }

    private static ClientHttpRequestFactory failingFactory(final String label) {

        return (uri, method) -> {

            throw new IOException(label + uri);
        };
    }

    private static ServiceResolverPort resolverFor(final String baseUrl) {

        return new StaticServiceResolver(Map.of(SERVICE, List.of(baseUrl)), new RoundRobinInstanceSelector());
    }

    private void stubChain(final String path) {

        given(builder.clone()).willReturn(builder);
        given(builder.build()).willReturn(restClient);
        given(restClient.method(any())).willReturn(requestSpec);
        given(requestSpec.uri(BASE_URL + path)).willReturn(requestSpec);
        given(requestSpec.retrieve()).willReturn(responseSpec);
    }
}
