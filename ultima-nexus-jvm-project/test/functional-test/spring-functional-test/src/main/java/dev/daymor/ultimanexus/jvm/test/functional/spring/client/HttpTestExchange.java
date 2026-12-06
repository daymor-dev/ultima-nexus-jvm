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

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;

/**
 * An exchange's status and headers, without its body.
 *
 * <p>
 * The two stacks disagree on what a decoded body is: a servlet exchange yields the value, a reactive
 * one yields a {@code Flux} of it. Nothing can be both, so the shape that ends a chain to read a
 * header — the {@code Location} of an accepted job, say — offers only what both stacks agree on. Use
 * {@link HttpTestResult} where the body itself is the point.
 * </p>
 *
 * {@snippet :
 *
 * final URI location = requestClient().post()
 *     .uri("/api/orders/bulk")
 *     .body(payload)
 *     .exchange()
 *     .expectStatus()
 *     .isAccepted()
 *     .returnResult(Void.class)
 *     .getResponseHeaders()
 *     .getLocation();
 * }
 *
 * @author Malcolm Rozé
 * @see    HttpTestResult
 * @since  0.9.0
 */
public interface HttpTestExchange {

    /**
     * Returns the response status.
     *
     * {@snippet :
     * assertThat(exchange.getStatus().value()).isEqualTo(202);
     * }
     *
     * @return The status of the exchange.
     */
    HttpStatusCode getStatus();

    /**
     * Returns the response headers.
     *
     * {@snippet :
     * assertThat(exchange.getResponseHeaders().getLocation()).isNotNull();
     * }
     *
     * @return The headers of the exchange.
     */
    HttpHeaders getResponseHeaders();

    /**
     * Returns the raw response body.
     *
     * <p>
     * Unlike a decoded body, the bytes mean the same thing on both stacks, so this is available
     * wherever an exchange is.
     * </p>
     *
     * {@snippet :
     *
     * final String body = new String(exchange.getResponseBodyContent(), StandardCharsets.UTF_8);
     * }
     *
     * @return The raw bytes of the response body.
     */
    byte[] getResponseBodyContent();
}
