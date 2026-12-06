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

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests {@link HttpTestClients}: a reactive client reads a response larger than the 256 KiB default of the codec,
 * as the OpenAPI document of an application with many entities is.
 */
class HttpTestClientsTest {

    /** The path serving the slow body. */
    private static final String SLOW = "/slow";

    /** The body the slow route answers. */
    private static final String LATE = "late";

    /** A delay above the 5 second default response timeout of the test client. */
    private static final long SLOW_MILLIS = 5500;

    /** The path serving the large body. */
    private static final String BIG = "/big";

    /** The size of the served body: above the default limit, below {@link HttpTestClients#MAX_BODY_BYTES}. */
    private static final int BODY_BYTES = 1024 * 1024;

    @Test
    void shouldWaitLongerThanTheDefaultResponseTimeoutWhenBindingReactiveClient() {

        final WebTestClient plain = WebTestClient.bindToRouterFunction(RouterFunctions.route()
            .GET(SLOW,
                request -> ServerResponse.ok()
                    .body(Mono.delay(Duration.ofMillis(SLOW_MILLIS)).map(tick -> LATE), String.class))
            .build()).build();

        final String read = HttpTestClients.of(plain)
            .get()
            .uri(SLOW)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        assertThat(read).isEqualTo(LATE);
    }

    @Test
    void shouldReadResponseLargerThanDefaultCodecLimitWhenBindingReactiveClient() {

        final String body = "x".repeat(BODY_BYTES);
        final WebTestClient plain
            = WebTestClient
                .bindToRouterFunction(
                    RouterFunctions.route().GET(BIG, request -> ServerResponse.ok().bodyValue(body)).build())
                .build();

        final String read = HttpTestClients.of(plain)
            .get()
            .uri(BIG)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        assertThat(read).hasSize(BODY_BYTES);
    }
}
