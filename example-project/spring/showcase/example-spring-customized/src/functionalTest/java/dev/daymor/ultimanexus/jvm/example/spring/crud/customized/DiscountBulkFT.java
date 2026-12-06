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

import java.util.List;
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
 * End-to-end functional test for {@code @Bulk(SAVE_ALL, UPDATE_ALL)}
 * on {@link Discount} — a {@code SPLIT}-mode entity backed by a Java
 * record domain with user-supplied request + response DTOs.
 *
 * <p>
 * Two distinct behaviours are pinned:
 * </p>
 * <ol>
 * <li>{@code SAVE_ALL} round-trips a batch through the user-supplied
 * {@code DiscountRequest} on the inbound side and the framework-
 * generated {@code DiscountDtoMapper} on the persistence side — the
 * record-domain Discount composes cleanly with the bulk envelope.</li>
 * <li>{@code UPDATE_ALL} with id-less request items reports per-item
 * failures via the {@code BulkResult} envelope. The user request
 * record {@code DiscountRequest} deliberately exposes no {@code id}
 * field; the bulk-update pipeline therefore cannot recover the
 * target row for any item and surfaces the documented
 * {@code "carries no identifier"} HTTP 400 per item — the
 * actionable scanEvent a developer would see if they enable
 * {@code UPDATE_ALL} on a SPLIT-mode entity whose wire request
 * omits the identifier.</li>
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
class DiscountBulkFT {

    /** HTTP base path for the generated controller. */
    private static final String DISCOUNTS_PATH = "/api/discounts";

    /** Bulk endpoint suffix. */
    private static final String BULK_PATH = DISCOUNTS_PATH + "/bulk";

    /** Request-body key for the discount code. */
    private static final String CODE_KEY = "code";

    /** Request-body key for the discount percent. */
    private static final String PERCENT_KEY = "percent";

    /** Bulk envelope items array key. */
    private static final String ITEMS_KEY = "items";

    /** First bulk item code. */
    private static final String CODE_ONE = "BULK10";

    /** Second bulk item code. */
    private static final String CODE_TWO = "BULK20";

    /** Third bulk item code. */
    private static final String CODE_THREE = "BULK30";

    /** Discount percent shared across the bulk items. */
    private static final double BULK_PERCENT = 10.0;

    /** JSON-path expression for the bulk-success count. */
    private static final String SUCCESS_COUNT_PATH = "$.successCount";

    /** JSON-path expression for the bulk-failure count. */
    private static final String FAILURE_COUNT_PATH = "$.failureCount";

    /** Expected count of successfully-persisted items. */
    private static final int EXPECTED_SUCCESS_COUNT = 3;

    /** HTTP 207 Multi-Status returned by lenient body-driven bulk replies. */
    private static final int MULTI_STATUS = 207;

    /** The injected web client. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldBulkSaveAllOnRecordShapedDomainWithSplitUserRequest() {

        final Map<String,
            List<Map<String, Object>>> body = Map.of(ITEMS_KEY,
                List.of(Map.of(CODE_KEY, CODE_ONE, PERCENT_KEY, BULK_PERCENT),
                    Map.of(CODE_KEY, CODE_TWO, PERCENT_KEY, BULK_PERCENT),
                    Map.of(CODE_KEY, CODE_THREE, PERCENT_KEY, BULK_PERCENT)));

        client.post()
            .uri(BULK_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(body)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(SUCCESS_COUNT_PATH)
            .isEqualTo(EXPECTED_SUCCESS_COUNT);
    }

    @Test
    void shouldReportPerItemFailureOnBulkUpdateAllWhenUserRequestOmitsId() {

        final Map<String, List<Map<String, Object>>> body
            = Map.of(ITEMS_KEY, List.of(Map.of(CODE_KEY, CODE_ONE, PERCENT_KEY, BULK_PERCENT),
                Map.of(CODE_KEY, CODE_TWO, PERCENT_KEY, BULK_PERCENT)));

        client.put()
            .uri(BULK_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(body)
            .exchange()
            .expectStatus()
            .isEqualTo(MULTI_STATUS)
            .expectBody()
            .jsonPath(SUCCESS_COUNT_PATH)
            .isEqualTo(0)
            .jsonPath(FAILURE_COUNT_PATH)
            .isEqualTo(2);
    }
}
