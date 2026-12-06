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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

/**
 * End-to-end functional test for the domain-invariant 422 path on
 * {@link Product}.
 *
 * <p>
 * The {@code Product} spec record declares a canonical-constructor
 * invariant — {@code price >= name.length()} — distinct from the
 * {@code @NotBlank} / {@code @Positive} bean-validation rules. A
 * request whose body satisfies Bean Validation but trips the
 * invariant must surface as HTTP 422 Unprocessable Entity with an
 * RFC 9457 {@code application/problem+json} body carrying
 * {@code code = "domain_invariant"} — not the 400 used for
 * bean-validation rejections, and not the 500 that a default
 * unhandled {@code IllegalArgumentException} would produce.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class ProductDomainInvariantFT {

    /** The HTTP base path for the generated product controller. */
    private static final String PRODUCTS_PATH = "/api/products";

    /** Request-body key for the product name. */
    private static final String NAME_KEY = "name";

    /** Request-body key for the product price. */
    private static final String PRICE_KEY = "price";

    /** JSON path for the response status. */
    private static final String STATUS_PATH = "$.status";

    /**
     * JSON path for the response title — the framework's
     * {@code SpringBaseWebAdapterException} writes the
     * {@code BaseException} code into the {@code title} member of
     * the RFC 9457 problem-detail body.
     */
    private static final String TITLE_PATH = "$.title";

    /** JSON path for the response detail (the invariant's human-readable message). */
    private static final String DETAIL_PATH = "$.detail";

    /** HTTP 422 UNPROCESSABLE ENTITY. */
    private static final int HTTP_UNPROCESSABLE_ENTITY = 422;

    /** Stable error code emitted by {@code DomainInvariantException} (rendered as RFC 9457 {@code title}). */
    private static final String DOMAIN_INVARIANT_CODE = "domain_invariant";

    /**
     * Name whose length (8) exceeds the price (1.0) used in the
     * request below, tripping the canonical-constructor invariant.
     */
    private static final String PARCEL_NAME = "Parcel";

    /** Price that satisfies {@code @Positive} but is below the name length. */
    private static final double TINY_PRICE = 1.0;

    /** The RestTestClient autowired into every test. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldReject422WhenSaveBodySatisfiesValidationButTripsDomainInvariant() {

        client.post()
            .uri(PRODUCTS_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.<String, Object>of(NAME_KEY, PARCEL_NAME, PRICE_KEY, TINY_PRICE))
            .exchange()
            .expectStatus()
            .isEqualTo(HTTP_UNPROCESSABLE_ENTITY)
            .expectBody()
            .jsonPath(STATUS_PATH)
            .isEqualTo(HTTP_UNPROCESSABLE_ENTITY)
            .jsonPath(TITLE_PATH)
            .isEqualTo(DOMAIN_INVARIANT_CODE)
            .jsonPath(DETAIL_PATH)
            .value((String detail) -> {

                if (!detail.contains(PRICE_KEY)) {

                    throw new AssertionError(
                        "Expected detail to mention '" + PRICE_KEY + "' but was '" + detail + '\'');
                }
            });
    }
}
