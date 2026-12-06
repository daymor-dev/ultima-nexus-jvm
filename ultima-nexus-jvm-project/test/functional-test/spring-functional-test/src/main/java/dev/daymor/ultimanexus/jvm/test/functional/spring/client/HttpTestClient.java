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

import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriBuilder;

/**
 * A functional test's view of an HTTP client, satisfied by a blocking or a reactive stack alike.
 *
 * <p>
 * The method names are Spring's own, so a request chain written against {@code RestTestClient} or
 * {@code WebTestClient} reads the same here and needs no rewriting. What the interface buys is the
 * supertype those two clients lack: a test declares this type, and the stack under test supplies the
 * adapter.
 * </p>
 *
 * <p>
 * Only the slice a functional test exercises is restated. Anything outside it stays on the concrete
 * client, which a test is still free to hold when it is deliberately stack-specific.
 * </p>
 *
 * {@snippet :
 * public class OrderFT implements FTTestBase {
 *
 *     @Override
 *     public HttpTestClient getClient() {
 *
 *         return HttpTestClients.of(restTestClient);
 *     }
 *
 *     @Test
 *     void shouldReturnOkWhenOrderExists() {
 *
 *         requestClient().get().uri("/api/orders/{id}", id).exchange().expectStatus().isOk();
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    HttpTestClients
 * @see    HttpTestResult
 * @since  0.9.0
 */
// The assertion names are Spring's own — isOk(), isEqualTo(), isArray() — and they return the next
// step of the chain rather than a boolean. Renaming them to satisfy the linguistics rule would break
// the very property the interface exists for: that an existing request chain compiles unchanged.
@SuppressWarnings("PMD.LinguisticNaming")
public interface HttpTestClient {

    /**
     * Starts a {@code GET} exchange.
     *
     * {@snippet :
     * requestClient().get().uri("/api/orders").exchange().expectStatus().isOk();
     * }
     *
     * @return The request spec to configure and exchange.
     */
    RequestSpec get();

    /**
     * Starts a {@code HEAD} exchange.
     *
     * {@snippet :
     * requestClient().head().uri("/api/orders/{id}", id).exchange().expectStatus().isOk();
     * }
     *
     * @return The request spec to configure and exchange.
     */
    RequestSpec head();

    /**
     * Starts a {@code POST} exchange.
     *
     * {@snippet :
     * requestClient().post().uri("/api/orders").contentType(MediaType.APPLICATION_JSON).body(json).exchange();
     * }
     *
     * @return The request spec to configure and exchange.
     */
    RequestSpec post();

    /**
     * Starts a {@code PUT} exchange.
     *
     * {@snippet :
     * requestClient().put().uri("/api/orders/{id}", id).body(json).exchange().expectStatus().isOk();
     * }
     *
     * @return The request spec to configure and exchange.
     */
    RequestSpec put();

    /**
     * Starts a {@code PATCH} exchange.
     *
     * {@snippet :
     * requestClient().patch().uri("/api/orders/{id}", id).body(patch).exchange().expectStatus().isOk();
     * }
     *
     * @return The request spec to configure and exchange.
     */
    RequestSpec patch();

    /**
     * Starts a {@code DELETE} exchange.
     *
     * {@snippet :
     * requestClient().delete().uri("/api/orders/{id}", id).exchange().expectStatus().isNoContent();
     * }
     *
     * @return The request spec to configure and exchange.
     */
    RequestSpec delete();

    /**
     * Starts an {@code OPTIONS} exchange.
     *
     * {@snippet :
     * requestClient().options().uri("/api/orders").exchange().expectStatus().isOk();
     * }
     *
     * @return The request spec to configure and exchange.
     */
    RequestSpec options();

    /**
     * Starts an exchange for an arbitrary method.
     *
     * {@snippet :
     * requestClient().method(HttpMethod.TRACE).uri("/api/orders").exchange();
     * }
     *
     * @param  httpMethod The method to send.
     * @return            The request spec to configure and exchange.
     */
    RequestSpec method(HttpMethod httpMethod);

    /**
     * Returns a copy of this client that sends the given header on every request.
     *
     * <p>
     * Both Spring clients reach this through {@code mutate().defaultHeader(…).build()}, but their
     * builders are unrelated types, so the chain cannot be exposed neutrally. The one thing a
     * functional test does with it — pin an {@code Authorization} header for a role — is offered
     * directly instead.
     * </p>
     *
     * {@snippet :
     *
     * final HttpTestClient asAdmin = getClient().mutateWithDefaultHeader("Authorization", "Bearer " + token);
     * }
     *
     * @param  name  The header to send on every request.
     * @param  value The value to send.
     * @return       A client carrying the header.
     */
    HttpTestClient mutateWithDefaultHeader(String name, String value);

    /**
     * A request being built: its target, its headers, its body.
     *
     * <p>
     * Blocking and reactive Spring split this across several nested interfaces and disagree on the
     * name of the single-value body method ({@code body} against {@code bodyValue}). Both are
     * collapsed here into the one shape a functional test writes.
     * </p>
     *
     * {@snippet :
     * requestClient().post()
     *     .uri("/api/orders")
     *     .contentType(MediaType.APPLICATION_JSON)
     *     .header("X-Tenant", "acme")
     *     .body("{\"sku\":\"A-1\"}")
     *     .exchange();
     * }
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    interface RequestSpec {

        /**
         * Targets a URI template, expanding any variables positionally.
         *
         * {@snippet :
         * requestClient().get().uri("/api/orders/{id}", id).exchange();
         * }
         *
         * @param  uriTemplate  The template to request.
         * @param  uriVariables The values to expand into the template.
         * @return              This spec.
         */
        RequestSpec uri(String uriTemplate, Object... uriVariables);

        /**
         * Targets a URI built from the client's base URL.
         *
         * {@snippet :
         * requestClient().get().uri(builder -> builder.path("/api/orders").queryParam("size", 5).build()).exchange();
         * }
         *
         * @param  uriFunction The function that builds the URI.
         * @return             This spec.
         */
        RequestSpec uri(Function<UriBuilder, URI> uriFunction);

        /**
         * Adds a request header.
         *
         * {@snippet :
         * requestClient().get().uri("/api/orders").header("If-None-Match", etag).exchange();
         * }
         *
         * @param  name   The header name.
         * @param  values The header values.
         * @return        This spec.
         */
        RequestSpec header(String name, String... values);

        /**
         * Sets the acceptable media types.
         *
         * {@snippet :
         * requestClient().get().uri("/api/orders").accept(MediaType.APPLICATION_JSON).exchange();
         * }
         *
         * @param  acceptableMediaTypes The media types to accept.
         * @return                      This spec.
         */
        RequestSpec accept(MediaType... acceptableMediaTypes);

        /**
         * Sets the body's media type.
         *
         * {@snippet :
         * requestClient().post().uri("/api/orders").contentType(MediaType.APPLICATION_JSON).body(json).exchange();
         * }
         *
         * @param  contentType The media type of the body.
         * @return             This spec.
         */
        RequestSpec contentType(MediaType contentType);

        /**
         * Sets the request body.
         *
         * <p>
         * Takes {@code Object} because a functional test sends a JSON string, a typed record or a
         * multipart {@code MultiValueMap} through the same call. The reactive adapter routes this to
         * {@code bodyValue}, which is that stack's name for the same single-value publish.
         * </p>
         *
         * {@snippet :
         * requestClient().post().uri("/api/orders").body("{\"sku\":\"A-1\"}").exchange();
         * }
         *
         * @param  body The body to send.
         * @return      This spec.
         */
        RequestSpec body(Object body);

        /**
         * Performs the exchange.
         *
         * {@snippet :
         * requestClient().get().uri("/api/orders").exchange().expectStatus().isOk();
         * }
         *
         * @return The response spec to assert on.
         */
        ResponseSpec exchange();
    }

    /**
     * A response awaiting assertions.
     *
     * {@snippet :
     * requestClient().get()
     *     .uri("/api/orders")
     *     .exchange()
     *     .expectStatus()
     *     .isOk()
     *     .expectBody()
     *     .jsonPath("$.content.length()")
     *     .isEqualTo(3);
     * }
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    interface ResponseSpec {

        /**
         * Begins asserting on the status.
         *
         * {@snippet :
         * requestClient().get().uri("/api/orders").exchange().expectStatus().isOk();
         * }
         *
         * @return The status assertions.
         */
        StatusAssertions expectStatus();

        /**
         * Begins asserting on the headers.
         *
         * {@snippet :
         * requestClient().get().uri("/api/orders").exchange().expectHeader().valueEquals("Vary", "Accept");
         * }
         *
         * @return The header assertions.
         */
        HeaderAssertions expectHeader();

        /**
         * Begins asserting on the raw body.
         *
         * {@snippet :
         * requestClient().get().uri("/api/orders").exchange().expectBody().jsonPath("$.id").exists();
         * }
         *
         * @return The body-content assertions.
         */
        BodyContentSpec expectBody();

        /**
         * Begins asserting on a body decoded to the given type.
         *
         * {@snippet :
         * requestClient().get().uri("/api/orders/count").exchange().expectBody(Long.class).isEqualTo(3L);
         * }
         *
         * @param  <B>      The decoded body type.
         * @param  bodyType The type to decode the body to.
         * @return          The typed body assertions.
         */
        <B> BodySpec<B> expectBody(Class<B> bodyType);

        /**
         * Ends the chain without reading the body.
         *
         * {@snippet :
         *
         * final HttpTestExchange exchange = requestClient().post()
         *     .uri("/api/orders/bulk")
         *     .body(payload)
         *     .exchange()
         *     .expectStatus()
         *     .isAccepted()
         *     .returnResult(Void.class);
         * }
         *
         * @param  bodyType The type the body would decode to, which this shape does not read.
         * @return          The status and headers of the exchange.
         */
        HttpTestExchange returnResult(Class<?> bodyType);
    }

    /**
     * Assertions on the response status. Each returns the response so the chain continues.
     *
     * {@snippet :
     * requestClient().post().uri("/api/orders").body(json).exchange().expectStatus().isCreated();
     * }
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    interface StatusAssertions {

        /**
         * Asserts {@code 200 OK}.
         *
         * {@snippet :
         * requestClient().get().uri("/api/orders").exchange().expectStatus().isOk();
         * }
         *
         * @return The response spec.
         */
        ResponseSpec isOk();

        /**
         * Asserts {@code 201 Created}.
         *
         * {@snippet :
         * requestClient().post().uri("/api/orders").body(json).exchange().expectStatus().isCreated();
         * }
         *
         * @return The response spec.
         */
        ResponseSpec isCreated();

        /**
         * Asserts {@code 202 Accepted}.
         *
         * {@snippet :
         * requestClient().post().uri("/api/orders/bulk").body(json).exchange().expectStatus().isAccepted();
         * }
         *
         * @return The response spec.
         */
        ResponseSpec isAccepted();

        /**
         * Asserts {@code 204 No Content}.
         *
         * {@snippet :
         * requestClient().delete().uri("/api/orders/{id}", id).exchange().expectStatus().isNoContent();
         * }
         *
         * @return The response spec.
         */
        ResponseSpec isNoContent();

        /**
         * Asserts {@code 400 Bad Request}.
         *
         * {@snippet :
         * requestClient().post().uri("/api/orders").body(malformedJson).exchange().expectStatus().isBadRequest();
         * }
         *
         * @return The response spec.
         */
        ResponseSpec isBadRequest();

        /**
         * Asserts {@code 401 Unauthorized}.
         *
         * {@snippet :
         * requestClient().get().uri("/api/orders").exchange().expectStatus().isUnauthorized();
         * }
         *
         * @return The response spec.
         */
        ResponseSpec isUnauthorized();

        /**
         * Asserts {@code 403 Forbidden}.
         *
         * {@snippet :
         * requestClient().delete().uri("/api/orders/{id}", id).exchange().expectStatus().isForbidden();
         * }
         *
         * @return The response spec.
         */
        ResponseSpec isForbidden();

        /**
         * Asserts {@code 404 Not Found}.
         *
         * {@snippet :
         * requestClient().get().uri("/api/orders/{id}", missing).exchange().expectStatus().isNotFound();
         * }
         *
         * @return The response spec.
         */
        ResponseSpec isNotFound();

        /**
         * Asserts {@code 304 Not Modified}.
         *
         * {@snippet :
         * requestClient().get().uri(path).header("If-None-Match", etag).exchange().expectStatus().isNotModified();
         * }
         *
         * @return The response spec.
         */
        ResponseSpec isNotModified();

        /**
         * Asserts any {@code 2xx} status.
         *
         * {@snippet :
         * requestClient().get().uri("/api/orders").exchange().expectStatus().is2xxSuccessful();
         * }
         *
         * @return The response spec.
         */
        ResponseSpec is2xxSuccessful();

        /**
         * Asserts any {@code 3xx} status.
         *
         * {@snippet :
         * requestClient().get().uri("/api/orders").exchange().expectStatus().is3xxRedirection();
         * }
         *
         * @return The response spec.
         */
        ResponseSpec is3xxRedirection();

        /**
         * Asserts an exact status code.
         *
         * {@snippet :
         * requestClient().get().uri("/api/orders").exchange().expectStatus().isEqualTo(429);
         * }
         *
         * @param  status The expected status code.
         * @return        The response spec.
         */
        ResponseSpec isEqualTo(int status);

        /**
         * Asserts an exact status.
         *
         * {@snippet :
         * requestClient().get().uri("/api/orders").exchange().expectStatus().isEqualTo(HttpStatus.GONE);
         * }
         *
         * @param  status The expected status.
         * @return        The response spec.
         */
        ResponseSpec isEqualTo(HttpStatusCode status);
    }

    /**
     * Assertions on the response headers. Each returns the response so the chain continues.
     *
     * {@snippet :
     * requestClient().get().uri("/api/orders").exchange().expectHeader().valueEquals("Vary", "Accept");
     * }
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    interface HeaderAssertions {

        /**
         * Asserts a header's exact values.
         *
         * {@snippet :
         * requestClient().get().uri("/api/orders").exchange().expectHeader().valueEquals("Vary", "Accept");
         * }
         *
         * @param  name   The header name.
         * @param  values The expected values.
         * @return        The response spec.
         */
        ResponseSpec valueEquals(String name, String... values);

        /**
         * Asserts a header exists, handing its value to the consumer.
         *
         * {@snippet :
         * requestClient().get()
         *     .uri("/api/orders")
         *     .exchange()
         *     .expectHeader()
         *     .value("ETag", etag -> assertThat(etag).isNotBlank());
         * }
         *
         * @param  name     The header name.
         * @param  consumer The assertion to run against the value.
         * @return          The response spec.
         */
        ResponseSpec value(String name, Consumer<String> consumer);

        /**
         * Asserts a header is present.
         *
         * {@snippet :
         * requestClient().get().uri("/api/orders").exchange().expectHeader().exists(HttpHeaders.ETAG);
         * }
         *
         * @param  name The header name.
         * @return      The response spec.
         */
        ResponseSpec exists(String name);

        /**
         * Asserts a header is absent.
         *
         * {@snippet :
         * requestClient().get().uri("/api/orders").exchange().expectHeader().doesNotExist("X-Deprecated");
         * }
         *
         * @param  name The header name.
         * @return      The response spec.
         */
        ResponseSpec doesNotExist(String name);
    }

    /**
     * Assertions on a body decoded to a known type.
     *
     * {@snippet :
     * requestClient().get().uri("/api/orders/count").exchange().expectBody(Long.class).isEqualTo(3L);
     * }
     *
     * @param  <B> The decoded body type.
     * @author     Malcolm Rozé
     * @since      0.9.0
     */
    interface BodySpec<B> {

        /**
         * Asserts the decoded body equals the expected value.
         *
         * {@snippet :
         * requestClient().get().uri("/api/orders/count").exchange().expectBody(Long.class).isEqualTo(3L);
         * }
         *
         * @param  expected The expected body.
         * @return          This spec.
         */
        BodySpec<B> isEqualTo(B expected);

        /**
         * Hands the decoded body to the consumer.
         *
         * {@snippet :
         * requestClient().get()
         *     .uri("/api/orders")
         *     .exchange()
         *     .expectBody(String.class)
         *     .value(body -> assertThat(body).contains("acme"));
         * }
         *
         * @param  consumer The assertion to run against the body.
         * @return          This spec.
         */
        BodySpec<B> value(Consumer<B> consumer);

        /**
         * Ends the chain.
         *
         * {@snippet :
         *
         * final HttpTestResult<String> result
         *     = requestClient().get().uri("/api/orders").exchange().expectBody(String.class).returnResult();
         * }
         *
         * @return The result of the exchange.
         */
        HttpTestResult<B> returnResult();
    }

    /**
     * Assertions on the raw response body, addressed by JSON path.
     *
     * {@snippet :
     * requestClient().get().uri("/api/orders").exchange().expectBody().jsonPath("$.content.length()").isEqualTo(3);
     * }
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    interface BodyContentSpec {

        /**
         * Begins asserting on the value at a JSON path.
         *
         * {@snippet :
         * requestClient().get().uri("/api/orders/{id}", id).exchange().expectBody().jsonPath("$.id").isEqualTo(id);
         * }
         *
         * @param  expression The JSON path expression.
         * @return            The JSON-path assertions.
         */
        JsonPathAssertions jsonPath(String expression);

        /**
         * Ends the chain, keeping the body as raw bytes.
         *
         * {@snippet :
         *
         * final HttpTestResult<byte[]> result
         *     = requestClient().get().uri("/api/orders").exchange().expectBody().returnResult();
         * }
         *
         * @return The result of the exchange.
         */
        HttpTestResult<byte[]> returnResult();
    }

    /**
     * Assertions on the value at a JSON path. Each returns the body so the chain continues.
     *
     * {@snippet :
     * requestClient().get()
     *     .uri("/api/orders")
     *     .exchange()
     *     .expectBody()
     *     .jsonPath("$.content.length()")
     *     .isEqualTo(3)
     *     .jsonPath("$.content[0].id")
     *     .exists();
     * }
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    interface JsonPathAssertions {

        /**
         * Asserts the value at the path equals the expected one.
         *
         * {@snippet :
         * requestClient().get().uri("/api/orders/{id}", id).exchange().expectBody().jsonPath("$.sku").isEqualTo("A-1");
         * }
         *
         * @param  expected The expected value.
         * @return          The body-content spec.
         */
        BodyContentSpec isEqualTo(Object expected);

        /**
         * Asserts a value exists at the path.
         *
         * {@snippet :
         * requestClient().post().uri("/api/orders").body(json).exchange().expectBody().jsonPath("$.id").exists();
         * }
         *
         * @return The body-content spec.
         */
        BodyContentSpec exists();

        /**
         * Asserts no value exists at the path.
         *
         * {@snippet :
         * requestClient().get().uri("/api/orders").exchange().expectBody().jsonPath("$.secret").doesNotExist();
         * }
         *
         * @return The body-content spec.
         */
        BodyContentSpec doesNotExist();

        /**
         * Asserts the value at the path is an array.
         *
         * {@snippet :
         * requestClient().get().uri("/api/orders").exchange().expectBody().jsonPath("$.content").isArray();
         * }
         *
         * @return The body-content spec.
         */
        BodyContentSpec isArray();

        /**
         * Hands the value at the path to the consumer, decoded to the inferred type.
         *
         * {@snippet :
         * requestClient().get()
         *     .uri("/api/orders")
         *     .exchange()
         *     .expectBody()
         *     .jsonPath("$.content")
         *     .value((List<Integer> ids) -> assertThat(ids).isSorted());
         * }
         *
         * @param  <T>      The type the value decodes to.
         * @param  consumer The assertion to run against the value.
         * @return          The body-content spec.
         */
        <T> BodyContentSpec value(Consumer<T> consumer);
    }
}
