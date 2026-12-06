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

import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriBuilder;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientCodec;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientException;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientMethod;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientPage;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientRequest;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

/**
 * Unit tests for {@link RestClientTransport}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class RestClientTransportTest {

    /** Sample logical service name. */
    private static final String SERVICE = "companies";

    /** Sample service base URL. */
    private static final String BASE_URL = "https://api.internal";

    /** Sample path template. */
    private static final String BY_ID = "/{id}";

    /** Sample created status. */
    private static final int STATUS_CREATED = 201;

    /** Sample not-found status. */
    private static final int STATUS_NOT_FOUND = 404;

    /** Sample not-found reason phrase. */
    private static final String NOT_FOUND = "Not Found";

    /** The label a call issued through the builder's own request factory is recorded under. */
    private static final String SHARED_LABEL = "shared ";

    /** The label a call issued through a service's own request factory is recorded under. */
    private static final String SERVICE_LABEL = "service ";

    /** A passthrough codec that treats the wire form as the raw string. */
    private final ClientCodec codec = new PassthroughCodec();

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
    void shouldReturnNeutralResponseDecodedThroughTheCodecWhenCallSucceeds() {

        final String created = "company-1";
        stubChain();
        given(requestSpec.contentType(MediaType.APPLICATION_JSON)).willReturn(requestSpec);
        given(requestSpec.body(created)).willReturn(requestSpec);
        given(responseSpec.toEntity(String.class)).willReturn(ResponseEntity.status(HttpStatus.CREATED).body(created));

        final RestClientTransport transport = new RestClientTransport(builder, codec, Map.of(SERVICE, BASE_URL));
        final ClientResponse response = transport.send(
            ClientRequest.builder(ClientMethod.POST, SERVICE, "/").body(created).responseType(String.class).build());

        assertThat(response.status()).isEqualTo(STATUS_CREATED);
        assertThat(response.body()).isEqualTo(created);
    }

    @Test
    void shouldReturnNullBodyWhenNoResponseTypeGiven() {

        stubChain();
        given(responseSpec.toEntity(String.class)).willReturn(ResponseEntity.noContent().build());

        final RestClientTransport transport = new RestClientTransport(builder, codec, Map.of(SERVICE, BASE_URL));
        final ClientResponse response = transport
            .send(ClientRequest.builder(ClientMethod.DELETE, SERVICE, BY_ID).pathVariable("id", "1").build());

        assertThat(response.body()).isNull();
    }

    @Test
    void shouldDecodeStatusWhenResponseFails() {

        stubChain();
        final RestClientResponseException failure = new RestClientResponseException(NOT_FOUND,
            HttpStatusCode.valueOf(STATUS_NOT_FOUND), NOT_FOUND, null, null, null);
        given(responseSpec.toEntity(String.class)).willThrow(failure);

        final RestClientTransport transport = new RestClientTransport(builder, codec, Map.of(SERVICE, BASE_URL));

        assertThatThrownBy(() -> transport.send(ClientRequest.builder(ClientMethod.GET, SERVICE, BY_ID)
            .pathVariable("id", "1")
            .responseType(String.class)
            .build())).isInstanceOf(ClientException.class)
            .extracting(exception -> ((ClientException) exception).status())
            .isEqualTo(STATUS_NOT_FOUND);
    }

    @Test
    void shouldTranslateTransportFailureToNeutralException() {

        stubChain();
        given(responseSpec.toEntity(String.class)).willThrow(new RestClientException("connect timeout"));

        final RestClientTransport transport = new RestClientTransport(builder, codec, Map.of(SERVICE, BASE_URL));

        assertThatThrownBy(() -> transport.send(ClientRequest.builder(ClientMethod.GET, SERVICE, BY_ID)
            .pathVariable("id", "1")
            .responseType(String.class)
            .build())).isInstanceOf(ClientException.class)
            .hasMessageContaining(SERVICE)
            .hasCauseInstanceOf(RestClientException.class);
    }

    @Test
    void shouldFailWhenServiceHasNoConfiguredBaseUrl() {

        final RestClientTransport transport = new RestClientTransport(builder, codec, Map.of());

        assertThatThrownBy(() -> transport.send(ClientRequest.builder(ClientMethod.GET, SERVICE, "/").build()))
            .isInstanceOf(ClientException.class)
            .hasMessageContaining(SERVICE);
    }

    @Test
    void shouldIssueCallThroughServiceBuilderWhenServiceHasOne() {

        final RestClient.Builder shared = RestClient.builder().requestFactory(failingFactory(SHARED_LABEL));
        final RestClientTransport transport = new RestClientTransport(shared, codec, Map.of(SERVICE, BASE_URL),
            Map.of(SERVICE, RestClient.builder().requestFactory(failingFactory(SERVICE_LABEL))));

        assertThatThrownBy(() -> transport.send(ClientRequest.builder(ClientMethod.GET, SERVICE, "/1").build()))
            .hasRootCauseMessage(SERVICE_LABEL + BASE_URL + "/1");
    }

    @Test
    void shouldIssueCallThroughSharedBuilderWhenServiceHasNoneOfItsOwn() {

        final RestClient.Builder shared = RestClient.builder().requestFactory(failingFactory(SHARED_LABEL));
        final RestClientTransport transport = new RestClientTransport(shared, codec, Map.of(SERVICE, BASE_URL),
            Map.of("billing", RestClient.builder().requestFactory(failingFactory(SERVICE_LABEL))));

        assertThatThrownBy(() -> transport.send(ClientRequest.builder(ClientMethod.GET, SERVICE, "/2").build()))
            .hasRootCauseMessage(SHARED_LABEL + BASE_URL + "/2");
    }

    private static ClientHttpRequestFactory failingFactory(final String label) {

        return (uri, method) -> {

            throw new IOException(label + uri);
        };
    }

    private void stubChain() {

        given(builder.clone()).willReturn(builder);
        given(builder.baseUrl(BASE_URL)).willReturn(builder);
        given(builder.build()).willReturn(restClient);
        given(restClient.method(any())).willReturn(requestSpec);
        given(requestSpec.uri(ArgumentMatchers.<Function<UriBuilder, URI>>any())).willReturn(requestSpec);
        given(requestSpec.retrieve()).willReturn(responseSpec);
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

            return (T) content;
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
