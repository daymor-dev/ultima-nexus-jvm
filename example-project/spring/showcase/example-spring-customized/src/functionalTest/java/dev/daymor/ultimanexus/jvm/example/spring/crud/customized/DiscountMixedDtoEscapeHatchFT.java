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

import java.nio.charset.StandardCharsets;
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
 * End-to-end functional test pinning the mixed-mode
 * {@code @GenerateDto} escape hatch on {@code Discount}: the user
 * supplies both {@code DiscountRequest} and {@code DiscountResponse}
 * while letting the framework generate the Domain↔DTO mapper that
 * bridges them to the domain.
 *
 * <p>
 * The FT proves three behaviors:
 * </p>
 * <ol>
 * <li>POST against the generated controller deserializes into the
 * user-written {@code DiscountRequest}, the framework's
 * {@code DiscountDtoMapper} bridges to the domain, and the entity is
 * persisted — proving the writer-side per-DTO-slot skip-emit
 * logic correctly substitutes the user record on the write
 * surface.</li>
 * <li>GET returns the user-written {@code DiscountResponse} shape —
 * proving the same on the read surface.</li>
 * <li>PUT also reuses the user-written {@code DiscountRequest} (which
 * has no {@code id} field) and succeeds — proving the generated
 * input adapter injects the URL path id onto the mapped domain via
 * {@code toBuilder().id(id).build()} so
 * {@code InputPortUpdateById}'s non-null-id guard passes.</li>
 * </ol>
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
class DiscountMixedDtoEscapeHatchFT {

    /** HTTP base path for the generated controller. */
    private static final String DISCOUNTS_PATH = "/api/discounts";

    /** Single-resource path template. */
    private static final String DISCOUNTS_BY_ID = DISCOUNTS_PATH + "/{id}";

    /** Request-body key for the discount code. */
    private static final String CODE_KEY = "code";

    /** Request-body key for the discount percent. */
    private static final String PERCENT_KEY = "percent";

    /** Initial discount code. */
    private static final String INITIAL_CODE = "SAVE10";

    /** Initial discount percent. */
    private static final double INITIAL_PERCENT = 10.0;

    /** Updated discount percent after PUT. */
    private static final double UPDATED_PERCENT = 25.0;

    /** JSON-path expression for the code in the wire response. */
    private static final String CODE_FIELD = "$.code";

    /** JSON-path expression for the percent in the wire response. */
    private static final String PERCENT_FIELD = "$.percent";

    /** The injected web client. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldRoundTripUserSuppliedRequestAndResponseRecordsOnSaveAndGet() {

        final String id = createCoupon();

        client.get()
            .uri(DISCOUNTS_BY_ID, id)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(CODE_FIELD)
            .isEqualTo(INITIAL_CODE)
            .jsonPath(PERCENT_FIELD)
            .isEqualTo(INITIAL_PERCENT);
    }

    @Test
    void shouldInjectPathIdOnPutWhenUserRequestRecordOmitsId() {

        final String id = createCoupon();

        client.put()
            .uri(DISCOUNTS_BY_ID, id)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of(CODE_KEY, INITIAL_CODE, PERCENT_KEY, UPDATED_PERCENT))
            .exchange()
            .expectStatus()
            .isOk();

        client.get()
            .uri(DISCOUNTS_BY_ID, id)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(CODE_FIELD)
            .isEqualTo(INITIAL_CODE)
            .jsonPath(PERCENT_FIELD)
            .isEqualTo(UPDATED_PERCENT);
    }

    private String createCoupon() {

        final byte[] response = client.post()
            .uri(DISCOUNTS_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of(CODE_KEY, INITIAL_CODE, PERCENT_KEY, INITIAL_PERCENT))
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody()
            .returnResult()
            .getResponseBody();
        return idFrom(new String(response, StandardCharsets.UTF_8));
    }

    private static String idFrom(final String json) {

        final int keyIndex = json.indexOf("\"id\"");
        final int colon = json.indexOf(':', keyIndex);
        final int firstQuote = json.indexOf('"', colon);
        final int secondQuote = json.indexOf('"', firstQuote + 1);
        return json.substring(firstQuote + 1, secondQuote);
    }
}
