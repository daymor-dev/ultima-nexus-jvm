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

package dev.daymor.ultimanexus.jvm.test.functional.spring.client;

import java.net.URI;
import java.util.function.Consumer;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.ExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient.RequestBodyUriSpec;
import org.springframework.test.web.servlet.client.RestTestClient.RequestHeadersSpec;
import org.springframework.test.web.servlet.client.RestTestClient.RequestHeadersUriSpec;
import org.springframework.web.util.UriBuilder;

/**
 * Binds the neutral client to a servlet stack, backed by Spring's {@link RestTestClient}.
 *
 * <p>
 * Every method forwards to the client of the same name; the adapter exists only to give the servlet
 * chain the supertype it lacks.
 * </p>
 *
 * {@snippet :
 *
 * @Override
 * public HttpTestClient getClient() {
 *
 *     return HttpTestClients.of(restTestClient);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    HttpTestClients
 * @since  0.9.0
 */
// The adapter mirrors a whole fluent chain, so it necessarily names every type in it. That is the
// coupling being measured, and splitting the class would scatter the mirror rather than reduce it.
@SuppressWarnings("PMD.CouplingBetweenObjects")
final class RestTestClientAdapter implements HttpTestClient {

    /** The servlet client every exchange is forwarded to. */
    private final RestTestClient delegate;

    RestTestClientAdapter(final RestTestClient delegate) {

        this.delegate = delegate;
    }

    @Override
    public RequestSpec get() {

        return new Request(delegate.get());
    }

    @Override
    public RequestSpec head() {

        return new Request(delegate.head());
    }

    @Override
    public RequestSpec post() {

        return new Request(delegate.post());
    }

    @Override
    public RequestSpec put() {

        return new Request(delegate.put());
    }

    @Override
    public RequestSpec patch() {

        return new Request(delegate.patch());
    }

    @Override
    public RequestSpec delete() {

        return new Request(delegate.delete());
    }

    @Override
    public RequestSpec options() {

        return new Request(delegate.options());
    }

    @Override
    public RequestSpec method(final HttpMethod httpMethod) {

        return new Request(delegate.method(httpMethod));
    }

    @Override
    public HttpTestClient mutateWithDefaultHeader(final String name, final String value) {

        return new RestTestClientAdapter(delegate.mutate().defaultHeader(name, value).build());
    }

    /**
     * Carries the servlet request through the chain.
     *
     * <p>
     * Spring splits the servlet request across {@code RequestBodyUriSpec} (which can still take a
     * URI and a body) and {@code RequestHeadersSpec} (which can no longer take either). The neutral
     * spec is one type, so this holds whichever the chain has reached and rejects a call the current
     * step cannot serve — a body after the headers stage, say — rather than silently dropping it.
     * </p>
     */
    // Spring hands the request back as a different interface at each stage; holding the stage that is
    // live and clearing the one that is spent IS the state machine, so the null assignment is the
    // transition rather than a smell. The coupling count is the size of the chain being adapted.
    @SuppressWarnings("PMD.NullAssignment")
    private static final class Request implements RequestSpec {

        /** Set for a method that can carry a body; it can still take a URI too. */
        @Nullable
        private RequestBodyUriSpec bodyCapable;

        /** Set for a body-less method, until the URI is given. */
        @Nullable
        private RequestHeadersUriSpec<?> uriOnly;

        /** Set once the URI is given, or once the body is. */
        @Nullable
        private RequestHeadersSpec<?> headers;

        private Request(final RequestBodyUriSpec bodyCapable) {

            this.bodyCapable = bodyCapable;
        }

        private Request(final RequestHeadersUriSpec<?> uriOnly) {

            this.uriOnly = uriOnly;
        }

        @Override
        public RequestSpec uri(final String uriTemplate, final Object... uriVariables) {

            if (bodyCapable != null) {

                bodyCapable.uri(uriTemplate, uriVariables);
            } else {

                headers = uriSpec().uri(uriTemplate, uriVariables);
                uriOnly = null;
            }
            return this;
        }

        @Override
        public RequestSpec uri(final Function<UriBuilder, URI> uriFunction) {

            if (bodyCapable != null) {

                bodyCapable.uri(uriFunction);
            } else {

                headers = uriSpec().uri(uriFunction);
                uriOnly = null;
            }
            return this;
        }

        @Override
        public RequestSpec header(final String name, final String... values) {

            if (bodyCapable != null) {

                bodyCapable.header(name, values);
            } else {

                headers = headersOnly().header(name, values);
            }
            return this;
        }

        @Override
        public RequestSpec accept(final MediaType... acceptableMediaTypes) {

            if (bodyCapable != null) {

                bodyCapable.accept(acceptableMediaTypes);
            } else {

                headers = headersOnly().accept(acceptableMediaTypes);
            }
            return this;
        }

        @Override
        public RequestSpec contentType(final MediaType contentType) {

            bodySpec().contentType(contentType);
            return this;
        }

        @Override
        public RequestSpec body(final Object requestBody) {

            headers = bodySpec().body(requestBody);
            this.bodyCapable = null;
            return this;
        }

        @Override
        public ResponseSpec exchange() {

            return new Response(current().exchange());
        }

        private RequestHeadersSpec<?> current() {

            if (bodyCapable != null) {

                return bodyCapable;
            }
            return headersOnly();
        }

        private RequestBodyUriSpec bodySpec() {

            if (bodyCapable == null) {

                throw new IllegalStateException("The request body was already set; it cannot be set twice.");
            }
            return bodyCapable;
        }

        private RequestHeadersSpec<?> headersOnly() {

            if (headers == null) {

                throw new IllegalStateException("The request has no URI yet.");
            }
            return headers;
        }

        private RequestHeadersUriSpec<?> uriSpec() {

            if (uriOnly == null) {

                throw new IllegalStateException("The request URI was already set.");
            }
            return uriOnly;
        }
    }

    /**
     * Forwards the servlet response, wrapping each assertion entry point.
     *
     * @param delegate the response being forwarded.
     */
    private record Response(RestTestClient.ResponseSpec delegate) implements ResponseSpec {

        @Override
        public StatusAssertions expectStatus() {

            return new Status(delegate.expectStatus());
        }

        @Override
        public HeaderAssertions expectHeader() {

            return new Header(delegate.expectHeader());
        }

        @Override
        public BodyContentSpec expectBody() {

            return new Content(delegate.expectBody());
        }

        @Override
        public <B> BodySpec<B> expectBody(final Class<B> bodyType) {

            return new Body<>(delegate.expectBody(bodyType));
        }

        @Override
        public HttpTestExchange returnResult(final Class<?> bodyType) {

            return new Exchange(delegate.returnResult(bodyType));
        }
    }

    /**
     * Forwards the servlet status assertions, re-wrapping the response each one returns.
     *
     * @param delegate the assertions being forwarded.
     */
    private record Status(org.springframework.test.web.servlet.client.StatusAssertions delegate)
        implements StatusAssertions {

        @Override
        public ResponseSpec isOk() {

            return new Response(delegate.isOk());
        }

        @Override
        public ResponseSpec isCreated() {

            return new Response(delegate.isCreated());
        }

        @Override
        public ResponseSpec isAccepted() {

            return new Response(delegate.isAccepted());
        }

        @Override
        public ResponseSpec isNoContent() {

            return new Response(delegate.isNoContent());
        }

        @Override
        public ResponseSpec isBadRequest() {

            return new Response(delegate.isBadRequest());
        }

        @Override
        public ResponseSpec isUnauthorized() {

            return new Response(delegate.isUnauthorized());
        }

        @Override
        public ResponseSpec isForbidden() {

            return new Response(delegate.isForbidden());
        }

        @Override
        public ResponseSpec isNotFound() {

            return new Response(delegate.isNotFound());
        }

        @Override
        public ResponseSpec isNotModified() {

            return new Response(delegate.isNotModified());
        }

        @Override
        public ResponseSpec is2xxSuccessful() {

            return new Response(delegate.is2xxSuccessful());
        }

        @Override
        public ResponseSpec is3xxRedirection() {

            return new Response(delegate.is3xxRedirection());
        }

        @Override
        public ResponseSpec isEqualTo(final int status) {

            return new Response(delegate.isEqualTo(status));
        }

        @Override
        public ResponseSpec isEqualTo(final HttpStatusCode status) {

            return new Response(delegate.isEqualTo(status));
        }
    }

    /**
     * Forwards the servlet header assertions.
     *
     * @param delegate the assertions being forwarded.
     */
    private record Header(org.springframework.test.web.servlet.client.HeaderAssertions delegate)
        implements HeaderAssertions {

        @Override
        public ResponseSpec valueEquals(final String name, final String... values) {

            return new Response(delegate.valueEquals(name, values));
        }

        @Override
        public ResponseSpec value(final String name, final Consumer<String> consumer) {

            return new Response(delegate.value(name, consumer));
        }

        @Override
        public ResponseSpec exists(final String name) {

            return new Response(delegate.exists(name));
        }

        @Override
        public ResponseSpec doesNotExist(final String name) {

            return new Response(delegate.doesNotExist(name));
        }
    }

    /**
     * Forwards the servlet typed-body assertions.
     *
     * @param delegate the assertions being forwarded.
     * @param <B>      the decoded body type.
     */
    private record Body<B>(RestTestClient.BodySpec<B, ?> delegate) implements BodySpec<B> {

        @Override
        public BodySpec<B> isEqualTo(final B expected) {

            return new Body<>(delegate.isEqualTo(expected));
        }

        @Override
        public BodySpec<B> value(final Consumer<B> consumer) {

            return new Body<>(delegate.value(consumer));
        }

        @Override
        public HttpTestResult<B> returnResult() {

            return new Result<>(delegate.returnResult());
        }
    }

    /**
     * Forwards the servlet raw-body assertions.
     *
     * @param delegate the assertions being forwarded.
     */
    private record Content(RestTestClient.BodyContentSpec delegate) implements BodyContentSpec {

        @Override
        public JsonPathAssertions jsonPath(final String expression) {

            return new Path(delegate.jsonPath(expression));
        }

        @Override
        public HttpTestResult<byte[]> returnResult() {

            return new Result<>(delegate.returnResult());
        }
    }

    /**
     * Forwards the servlet JSON-path assertions.
     *
     * @param delegate the assertions being forwarded.
     */
    private record Path(org.springframework.test.web.servlet.client.JsonPathAssertions delegate)
        implements JsonPathAssertions {

        @Override
        public BodyContentSpec isEqualTo(final Object expected) {

            return new Content(delegate.isEqualTo(expected));
        }

        @Override
        public BodyContentSpec exists() {

            return new Content(delegate.exists());
        }

        @Override
        public BodyContentSpec doesNotExist() {

            return new Content(delegate.doesNotExist());
        }

        @Override
        public BodyContentSpec isArray() {

            return new Content(delegate.isArray());
        }

        @Override
        public <T> BodyContentSpec value(final Consumer<T> consumer) {

            return new Content(delegate.value(consumer));
        }
    }

    /**
     * Forwards a servlet exchange whose body the caller does not read.
     *
     * @param delegate the exchange being forwarded.
     */
    private record Exchange(ExchangeResult delegate) implements HttpTestExchange {

        @Override
        public HttpStatusCode getStatus() {

            return delegate.getStatus();
        }

        @Override
        public HttpHeaders getResponseHeaders() {

            return delegate.getResponseHeaders();
        }

        @Override
        public byte[] getResponseBodyContent() {

            return delegate.getResponseBodyContent().clone();
        }
    }

    /**
     * Forwards the servlet exchange result.
     *
     * @param delegate the result being forwarded.
     * @param <T>      the decoded body type.
     */
    private record Result<T>(EntityExchangeResult<T> delegate) implements HttpTestResult<T> {

        @Override
        public HttpStatusCode getStatus() {

            return delegate.getStatus();
        }

        @Override
        public HttpHeaders getResponseHeaders() {

            return delegate.getResponseHeaders();
        }

        @Override
        public byte[] getResponseBodyContent() {

            return delegate.getResponseBodyContent().clone();
        }

        @Override
        @Nullable
        public T getResponseBody() {

            return delegate.getResponseBody();
        }
    }
}
