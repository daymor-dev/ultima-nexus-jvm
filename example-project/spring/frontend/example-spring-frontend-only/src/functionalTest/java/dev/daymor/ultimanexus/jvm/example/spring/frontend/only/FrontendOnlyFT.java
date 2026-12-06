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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.only;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.vaadin.flow.router.Route;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientPage;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientTransport;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendDataAccessor;
import dev.daymor.ultimanexus.jvm.example.spring.frontend.only.client.ProductClient;
import dev.daymor.ultimanexus.jvm.example.spring.frontend.only.dto.ProductResponse;
import dev.daymor.ultimanexus.jvm.example.spring.frontend.only.frontend.ProductFrontendDataAccessor;
import dev.daymor.ultimanexus.jvm.example.spring.frontend.only.frontend.ProductListView;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test for the frontend-only topology: a standalone frontend
 * deployable that reaches a remote backend over the generated typed client.
 *
 * <p>
 * The application generates no backend — only the {@code ProductClient}, the wire
 * DTO records, the Vaadin and htmx views and the rendition proxy. This test stands
 * up a stub {@code product} backend on its own port and points the application's
 * client at it, proving the frontend's data path reaches a remote backend end to
 * end, and that a picture the browser loads from the frontend's own origin is read
 * from the backend through the client.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
// The framework's filter chain is on by default and ends in anyRequest().authenticated(); nothing in this
// example is secured for it to enforce, and the browser-facing routes are exercised anonymously here.
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
class FrontendOnlyFT {

    /** The product name the stub backend serves and the client must fetch. */
    private static final String PRODUCT_NAME = "Desk lamp";

    /** The product the stub backend serves. */
    private static final String PRODUCT_ID = "11111111-1111-1111-1111-111111111111";

    /** The stub backend's product collection. */
    private static final String PRODUCTS = "/products";

    /** The product picture's rendition segment, before the variant. */
    private static final String THUMBNAIL_VARIANTS = "/" + PRODUCT_ID + "/photoThumbnail/variants/";

    /** The rendition the declaration names, and the backend serves. */
    private static final String DECLARED_VARIANT = "144.webp";

    /** The rendition the frontend reads from its own origin. */
    private static final String PROXIED_THUMBNAIL = "/api" + PRODUCTS + THUMBNAIL_VARIANTS;

    /** The rendition the stub backend serves. */
    private static final String BACKEND_THUMBNAIL = PRODUCTS + THUMBNAIL_VARIANTS + DECLARED_VARIANT;

    /** The rendition's media type. */
    private static final String WEBP = "image/webp";

    /** The length a response without a body is announced with. */
    private static final long NO_BODY = -1;

    /** The bytes the stub backend serves as the small thumbnail. */
    private static final byte[] THUMBNAIL = "webp-bytes".getBytes(StandardCharsets.UTF_8);

    /** The stub backend, on a free loopback port of its own. */
    private static final HttpServer BACKEND = startBackend();

    /** The application context used to resolve the generated frontend beans. */
    @Autowired
    private ApplicationContext applicationContext;

    /** The application's own transport, pointed at the stub backend. */
    @Autowired
    private ClientTransport transport;

    /** Calls the frontend application as a browser does. */
    @Autowired
    private RestTestClient client;

    @DynamicPropertySource
    static void pointProductAtTheStub(final DynamicPropertyRegistry registry) {

        registry.add("ultima-nexus.client.services.product.base-url",
            () -> "http://127.0.0.1:" + BACKEND.getAddress().getPort());
    }

    @AfterAll
    static void stopBackend() {

        BACKEND.stop(0);
    }

    @Test
    void shouldFetchRemoteProductsOverTheGeneratedClient() {

        final ClientPage<ProductResponse> page
            = new ProductClient(transport).findAll(ProductFilterRequest.empty(), null, null, null);

        assertThat(page.content()).as("the generated client fetches the remote product over the transport")
            .extracting(ProductResponse::name)
            .contains(PRODUCT_NAME);
    }

    @Test
    void shouldBindGeneratedFrontendToTheClientWithNoBackend() {

        final FrontendDataAccessor<?, ?> accessor = applicationContext.getBean(ProductFrontendDataAccessor.class);

        assertThat(accessor).as("the generated data accessor implements the neutral frontend seam")
            .isInstanceOf(FrontendDataAccessor.class);

        final Route route = ProductListView.class.getAnnotation(Route.class);

        assertThat(route).as("the generated Vaadin list view carries a @Route").isNotNull();
        assertThat(route.value()).as("the list view is routed at the entity path").isEqualTo("products");
    }

    @Test
    void shouldServeTheThumbnailFromTheBackendOnTheFrontendsOwnOrigin() {

        final byte[] served = client.get()
            .uri(PROXIED_THUMBNAIL + DECLARED_VARIANT)
            .exchange()
            .expectStatus()
            .isOk()
            .expectHeader()
            .valueEquals(HttpHeaders.CACHE_CONTROL, "no-cache, private")
            .expectHeader()
            .contentType(WEBP)
            .expectBody(byte[].class)
            .returnResult()
            .getResponseBody();

        assertThat(served).as("the proxy streams the backend's rendition unchanged").isEqualTo(THUMBNAIL);
    }

    @Test
    void shouldAnswerNotFoundForVariantTheDeclarationDoesNotName() {

        client.get().uri(PROXIED_THUMBNAIL + "999.webp").exchange().expectStatus().isNotFound();
    }

    /**
     * Starts the stub {@code product} backend: a one-product listing, and the small thumbnail of that product.
     *
     * @return the running server.
     */
    private static HttpServer startBackend() {

        try {

            final HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            server.createContext(PRODUCTS, FrontendOnlyFT::answer);
            server.start();

            return server;
        } catch (final IOException failure) {

            throw new UncheckedIOException("The stub backend could not start", failure);
        }
    }

    private static void answer(final HttpExchange exchange) throws IOException {

        final String path = exchange.getRequestURI().getPath();

        if (PRODUCTS.equals(path)) {

            respond(exchange, "application/json",
                ("{\"content\":[{\"id\":\"" + PRODUCT_ID + "\",\"name\":\"" + PRODUCT_NAME + "\"}]}")
                    .getBytes(StandardCharsets.UTF_8));
        } else if (BACKEND_THUMBNAIL.equals(path)) {

            respond(exchange, WEBP, THUMBNAIL);
        } else {

            exchange.sendResponseHeaders(HttpStatus.NOT_FOUND.value(), NO_BODY);
            exchange.close();
        }
    }

    private static void respond(final HttpExchange exchange, final String contentType, final byte[] body)
        throws IOException {

        exchange.getResponseHeaders().add(HttpHeaders.CONTENT_TYPE, contentType);
        exchange.sendResponseHeaders(HttpStatus.OK.value(), body.length);

        try (OutputStream out = exchange.getResponseBody()) {

            out.write(body);
        }
    }
}
