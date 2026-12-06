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

package dev.daymor.ultimanexus.jvm.test.functional.spring.observability;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test interface proving the framework's per-request
 * correlation-id filter echoes the {@code X-Request-ID} header back on
 * the response.
 *
 * <p>
 * The framework's {@code MdcCorrelationIdFilter} runs once per request
 * in any servlet web application: it reads the inbound
 * {@code X-Request-ID} (or generates a UUID when absent), binds it onto
 * the logging context for the duration of the request, and echoes it
 * back on the response so the caller can correlate. The behaviour is
 * universal — it is not tied to any per-entity annotation — so this
 * suite exercises it through the entity's collection endpoint.
 * </p>
 *
 * <p>
 * Compose this interface in a concrete FT class; the generator supplies
 * the request bodies it needs from the read / write suites it sits
 * alongside.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class CompanyFT implements FTCorrelationIdTest {
 *     // request bodies supplied by the generator
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTCorrelationIdTest extends FTTestBase {

    /** Inbound / outbound correlation-id header. */
    String REQUEST_ID_HEADER = "X-Request-ID";

    /** A fixed inbound id so the response echo can be asserted exactly. */
    String CUSTOM_REQUEST_ID = "ft-correlation-id-1234";

    /**
     * Sends a read with an inbound {@code X-Request-ID} and asserts the
     * filter echoes the same id back on the response.
     */
    @Test
    @DisplayName("X-Request-ID is echoed back on the response when supplied by the caller")
    default void shouldEchoInboundRequestIdHeaderOnResponse() {

        final HttpHeaders responseHeaders = requestClient().get()
            .uri(getBasePath())
            .header(REQUEST_ID_HEADER, CUSTOM_REQUEST_ID)
            .exchange()
            .expectBody()
            .returnResult()
            .getResponseHeaders();

        assertThat(responseHeaders.getFirst(REQUEST_ID_HEADER))
            .as("The inbound X-Request-ID must be echoed back unchanged")
            .isEqualTo(CUSTOM_REQUEST_ID);
    }

    /**
     * Sends a read with no inbound {@code X-Request-ID} and asserts the
     * filter generates and returns one on the response.
     */
    @Test
    @DisplayName("X-Request-ID is generated and returned when the caller supplies none")
    default void shouldGenerateRequestIdHeaderWhenAbsent() {

        final HttpHeaders responseHeaders
            = requestClient().get().uri(getBasePath()).exchange().expectBody().returnResult().getResponseHeaders();

        assertThat(responseHeaders.getFirst(REQUEST_ID_HEADER))
            .as("The filter must generate an X-Request-ID when the caller supplies none")
            .isNotBlank();
    }
}
