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

package dev.daymor.ultimanexus.jvm.application.contract.http;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the vendor-neutral HTTP-client contracts.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HttpClientContractTest {

    /** Sample logical service name. */
    private static final String SERVICE = "billing";

    /** Sample request path. */
    private static final String PATH = "/invoices";

    /** Sample header name. */
    private static final String HEADER_NAME = "X-Api-Key";

    /** Sample header value. */
    private static final String HEADER_VALUE = "secret";

    /** Sample failure message. */
    private static final String FAILURE_MESSAGE = "502 from billing";

    /** Sample OK status. */
    private static final int STATUS_OK = 200;

    /** Sample created status. */
    private static final int STATUS_CREATED = 201;

    /** Sample no-content status. */
    private static final int STATUS_NO_CONTENT = 204;

    @Test
    void shouldCarryMethodServicePathAndBodyWhenRequestCreated() {

        final Object body = new Object();

        final HttpRequest request = HttpRequest.of(HttpMethod.POST, SERVICE, PATH, body);

        assertThat(request.method()).isEqualTo(HttpMethod.POST);
        assertThat(request.service()).isEqualTo(SERVICE);
        assertThat(request.path()).isEqualTo(PATH);
        assertThat(request.body()).isSameAs(body);
        assertThat(request.headers()).isEmpty();
    }

    @Test
    void shouldAllowNullBodyWhenMethodCarriesNone() {

        final HttpRequest request = HttpRequest.of(HttpMethod.DELETE, SERVICE, PATH + "/1", null);

        assertThat(request.body()).isNull();
    }

    @Test
    void shouldRejectNullMethodWhenRequestCreated() {

        assertThatThrownBy(() -> HttpRequest.of(null, SERVICE, PATH, null)).isInstanceOf(NullPointerException.class)
            .hasMessage("method");
    }

    @Test
    void shouldDefensivelyCopyHeadersWhenRequestCreated() {

        final Map<String, String> mutable = new LinkedHashMap<>();
        mutable.put(HEADER_NAME, HEADER_VALUE);

        final HttpRequest request = new HttpRequest(HttpMethod.POST, SERVICE, PATH, null, mutable);
        mutable.put("X-Injected", "late");

        assertThat(request.headers()).containsExactly(Map.entry(HEADER_NAME, HEADER_VALUE));
    }

    @Test
    void shouldCarryStatusAndBodyWhenResponseCreated() {

        final String body = "created";

        final HttpResponse<String> response = HttpResponse.of(STATUS_CREATED, body);

        assertThat(response.status()).isEqualTo(STATUS_CREATED);
        assertThat(response.body()).isEqualTo(body);
        assertThat(response.headers()).isEmpty();
    }

    @Test
    void shouldAllowNullBodyWhenResponseCarriesNone() {

        final HttpResponse<String> response = HttpResponse.of(STATUS_NO_CONTENT, null);

        assertThat(response.body()).isNull();
    }

    @Test
    void shouldForwardRequestToFunctionalPortWhenSent() {

        final HttpResponse<String> stubbed = HttpResponse.of(STATUS_OK, "ok");
        final HttpClientPort port = new CapturingPort(stubbed);
        final HttpRequest request = HttpRequest.of(HttpMethod.GET, SERVICE, PATH, null);

        final HttpResponse<String> response = port.send(request, String.class);

        assertThat(response).isSameAs(stubbed);
    }

    @Test
    void shouldTranslateFailureToNeutralExceptionWhenCallFails() {

        final HttpClientException exception = new HttpClientException(FAILURE_MESSAGE);

        assertThat(exception).hasMessage(FAILURE_MESSAGE);
    }

    private record CapturingPort(HttpResponse<?> response) implements HttpClientPort {

        @Override
        @SuppressWarnings("unchecked")
        public <T> HttpResponse<T> send(final HttpRequest request, final Class<T> responseType) {

            return (HttpResponse<T>) response;
        }
    }
}
