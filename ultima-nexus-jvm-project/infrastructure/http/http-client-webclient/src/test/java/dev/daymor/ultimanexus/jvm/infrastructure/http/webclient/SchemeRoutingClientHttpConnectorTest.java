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

import java.net.URI;
import java.util.function.Function;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.boot.http.client.reactive.ClientHttpConnectorBuilder;
import org.springframework.http.HttpMethod;
import org.springframework.http.client.reactive.ClientHttpConnector;
import org.springframework.http.client.reactive.ClientHttpRequest;
import org.springframework.http.client.reactive.ClientHttpResponse;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

/**
 * Unit tests for the routing of {@link SchemeRoutingClientHttpConnector} and
 * for the Spring Boot connector builders it applies to.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class SchemeRoutingClientHttpConnectorTest {

    /** The path every routed call targets. */
    private static final String INVOICES = "/invoices";

    /** The connector a cleartext call is expected to be made through. */
    @Mock
    private ClientHttpConnector cleartext;

    /** The connector every other call is expected to be made through. */
    @Mock
    private ClientHttpConnector secure;

    /** The response the chosen connector answers with. */
    @Mock
    private ClientHttpResponse response;

    /** The callback writing the request. */
    private final Function<ClientHttpRequest, Mono<Void>> callback = request -> Mono.empty();

    @Test
    void shouldConnectThroughCleartextConnectorWhenSchemeIsHttp() {

        final URI uri = URI.create("http://billing.internal" + INVOICES);
        final Mono<ClientHttpResponse> answer = Mono.just(response);
        given(cleartext.connect(HttpMethod.POST, uri, callback)).willReturn(answer);
        final SchemeRoutingClientHttpConnector connector = new SchemeRoutingClientHttpConnector(cleartext, secure);

        final Mono<ClientHttpResponse> connected = connector.connect(HttpMethod.POST, uri, callback);

        assertThat(connected).isSameAs(answer);
    }

    @Test
    void shouldConnectThroughSecureConnectorWhenSchemeIsHttps() {

        final URI uri = URI.create("https://billing.internal" + INVOICES);
        final Mono<ClientHttpResponse> answer = Mono.just(response);
        given(secure.connect(HttpMethod.POST, uri, callback)).willReturn(answer);
        final SchemeRoutingClientHttpConnector connector = new SchemeRoutingClientHttpConnector(cleartext, secure);

        final Mono<ClientHttpResponse> connected = connector.connect(HttpMethod.POST, uri, callback);

        assertThat(connected).isSameAs(answer);
    }

    @Test
    void shouldBuildRoutingConnectorWhenBuilderCreatesJdkConnectors() {

        final boolean built = SchemeRoutingClientHttpConnector
            .withoutCleartextUpgrade(ClientHttpConnectorBuilder.jdk(), HttpClientSettings.defaults())
            .isPresent();

        assertThat(built).isTrue();
    }

    @Test
    void shouldBuildNoRoutingConnectorWhenBuilderIsNotJdk() {

        final ClientHttpConnectorBuilder<ClientHttpConnector> other = settings -> secure;

        final boolean built
            = SchemeRoutingClientHttpConnector.withoutCleartextUpgrade(other, HttpClientSettings.defaults())
                .isPresent();

        assertThat(built).isFalse();
    }

    @Test
    void shouldCreateRoutingConnectorWhenBuilderCreatesJdkConnectors() {

        final ClientHttpConnector created
            = SchemeRoutingClientHttpConnector.create(ClientHttpConnectorBuilder.jdk(), HttpClientSettings.defaults());

        assertThat(created).isInstanceOf(SchemeRoutingClientHttpConnector.class);
    }

    @Test
    void shouldCreateBuilderConnectorWhenBuilderIsNotJdk() {

        final ClientHttpConnectorBuilder<ClientHttpConnector> other = settings -> secure;

        final ClientHttpConnector created
            = SchemeRoutingClientHttpConnector.create(other, HttpClientSettings.defaults());

        assertThat(created).isSameAs(secure);
    }
}
