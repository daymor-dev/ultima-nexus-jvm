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

package dev.daymor.ultimanexus.jvm.infrastructure.http.factory;

import java.io.IOException;
import java.net.URI;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.http.HttpMethod;
import org.springframework.http.client.ClientHttpRequest;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

/**
 * Unit tests for the routing of {@link SchemeRoutingRequestFactory} and for
 * the Spring Boot factory builders it applies to.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class SchemeRoutingRequestFactoryTest {

    /** The factory a cleartext request is expected to be created through. */
    @Mock
    private ClientHttpRequestFactory cleartext;

    /** The factory every other request is expected to be created through. */
    @Mock
    private ClientHttpRequestFactory secure;

    /** The request the chosen factory creates. */
    @Mock
    private ClientHttpRequest request;

    @Test
    void shouldCreateRequestThroughCleartextFactoryWhenSchemeIsHttp() throws IOException {

        final URI uri = URI.create("http://billing.internal/invoices");
        given(cleartext.createRequest(uri, HttpMethod.POST)).willReturn(request);
        final SchemeRoutingRequestFactory factory = new SchemeRoutingRequestFactory(cleartext, secure);

        final ClientHttpRequest created = factory.createRequest(uri, HttpMethod.POST);

        assertThat(created).isSameAs(request);
    }

    @Test
    void shouldCreateRequestThroughSecureFactoryWhenSchemeIsHttps() throws IOException {

        final URI uri = URI.create("https://billing.internal/invoices");
        given(secure.createRequest(uri, HttpMethod.POST)).willReturn(request);
        final SchemeRoutingRequestFactory factory = new SchemeRoutingRequestFactory(cleartext, secure);

        final ClientHttpRequest created = factory.createRequest(uri, HttpMethod.POST);

        assertThat(created).isSameAs(request);
    }

    @Test
    void shouldBuildRoutingFactoryWhenBuilderCreatesJdkFactories() {

        final HttpClientSettings settings = HttpClientSettings.defaults();

        final boolean built
            = SchemeRoutingRequestFactory.withoutCleartextUpgrade(ClientHttpRequestFactoryBuilder.jdk(), settings)
                .isPresent();

        assertThat(built).isTrue();
    }

    @Test
    void shouldBuildNoRoutingFactoryWhenBuilderSpeaksHttp11OnCleartext() {

        final HttpClientSettings settings = HttpClientSettings.defaults();

        final boolean built
            = SchemeRoutingRequestFactory.withoutCleartextUpgrade(ClientHttpRequestFactoryBuilder.simple(), settings)
                .isPresent();

        assertThat(built).isFalse();
    }

    @Test
    void shouldCreateRoutingFactoryWhenBuilderCreatesJdkFactories() {

        final ClientHttpRequestFactory created
            = SchemeRoutingRequestFactory.create(ClientHttpRequestFactoryBuilder.jdk(), HttpClientSettings.defaults());

        assertThat(created).isInstanceOf(SchemeRoutingRequestFactory.class);
    }

    @Test
    void shouldCreateBuilderFactoryWhenBuilderSpeaksHttp11OnCleartext() {

        final ClientHttpRequestFactory created = SchemeRoutingRequestFactory
            .create(ClientHttpRequestFactoryBuilder.simple(), HttpClientSettings.defaults());

        assertThat(created).isInstanceOf(SimpleClientHttpRequestFactory.class);
    }
}
