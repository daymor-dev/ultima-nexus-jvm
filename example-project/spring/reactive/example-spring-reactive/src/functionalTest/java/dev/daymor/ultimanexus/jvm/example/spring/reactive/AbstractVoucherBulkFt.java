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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

/**
 * What the voucher bulk write suites share: the booted application and its client, the endpoints, the request and
 * response keys, the status values and
 * the few helpers that create and read a voucher through the single-row endpoints.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
// A shared fixture base: it holds the booted application and helpers, and has nothing for a suite to implement.
@SuppressWarnings("PMD.AbstractClassWithoutAbstractMethod")
abstract class AbstractVoucherBulkFt {

    /** The generated collection endpoint. */
    static final String VOUCHERS = "/api/vouchers";

    /** The body-driven bulk endpoint. */
    static final String BULK = VOUCHERS + "/bulk";

    /** The single-row endpoint. */
    static final String VOUCHER_BY_ID = VOUCHERS + "/{id}";

    /** The envelope key holding the items. */
    static final String ITEMS = "items";

    /** The request key of the client names. */
    static final String CLIENT_IDS = "clientIds";

    /** The request key of a voucher's identifier. */
    static final String ID = "id";

    /** The request key of a voucher's code. */
    static final String CODE = "code";

    /** The request key of a voucher's balance. */
    static final String BALANCE = "balance";

    /** A balance the table's check allows. */
    static final int POSITIVE_BALANCE = 5;

    /** A balance the table's check refuses. */
    static final int NEGATIVE_BALANCE = -1;

    /** The status a partially successful bulk request answers. */
    static final int MULTI_STATUS = 207;

    /** The status of a replaced or patched item. */
    static final String UPDATED = "UPDATED";

    /** The status of an item the store or the service refused. */
    static final String FAILED = "FAILED";

    /** The status of an item that was not touched. */
    static final String SKIPPED = "SKIPPED";

    /** The JSON path of the first outcome's status. */
    static final String FIRST_STATUS = "$.outcomes[0].status";

    /** The JSON path of the second outcome's status. */
    static final String SECOND_STATUS = "$.outcomes[1].status";

    /** The JSON path of the first outcome's client name. */
    static final String FIRST_CLIENT_ID = "$.outcomes[0].clientId";

    /** The JSON path of the first outcome's stored code. */
    static final String FIRST_CODE = "$.outcomes[0].item.code";

    /** The media type of a merge patch. */
    static final MediaType MERGE_PATCH = MediaType.parseMediaType("application/merge-patch+json");

    /** The request header making a bulk request replay-safe. */
    static final String IDEMPOTENCY_KEY = "Idempotency-Key";

    /** The status of an item refused as invalid input. */
    static final int BAD_REQUEST = 400;

    /** The status of a key reused with another body. */
    static final int UNPROCESSABLE = 422;

    /** The default item cap of one request. */
    static final int DEFAULT_CAP = 100;

    /** The length of the random suffix that keeps codes unique. */
    static final int SUFFIX_LENGTH = 8;

    /** The status of a missing row. */
    static final int NOT_FOUND = 404;

    /** A balance used by a patch. */
    static final int PATCHED_BALANCE = 9;

    /** The JSON path of the first outcome's error status. */
    static final String FIRST_ERROR_STATUS = "$.outcomes[0].error.status";

    /** The key of a patch document in a patch envelope. */
    static final String PATCH = "patch";

    /** The code prefix of a replace the table refuses. */
    static final String REPLACE_BAD = "replace-bad";

    /** The response header forbidding storage. */
    static final String CACHE_CONTROL = "Cache-Control";

    /** The value of {@code Cache-Control} on a replayable response. */
    static final String NO_STORE = "no-store";

    /** The marker of the identifier in a response. */
    static final String ID_FIELD = "\"id\":\"";

    /** The marker of the code in a response. */
    static final String CODE_FIELD = "\"code\":\"";

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Mints the bearer token every request needs. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** The reactive HTTP test client bound to the running server. */
    private WebTestClient webTestClient;

    @BeforeEach
    void bindClient() {

        webTestClient = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
    }

    final WebTestClient client() {

        return webTestClient;
    }

    String created(final String code) {

        final byte[] body = webTestClient.post()
            .uri(VOUCHERS)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(CODE, code, BALANCE, POSITIVE_BALANCE))
            .exchange()
            .expectStatus()
            .is2xxSuccessful()
            .expectBody()
            .returnResult()
            .getResponseBodyContent();

        return field(new String(body, StandardCharsets.UTF_8), ID_FIELD);
    }

    String codeOf(final String id) {

        final byte[] body = webTestClient.get()
            .uri(VOUCHER_BY_ID, id)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .returnResult()
            .getResponseBodyContent();

        return field(new String(body, StandardCharsets.UTF_8), CODE_FIELD);
    }

    static Map<String, Object> voucher(final String id, final String code, final int balance) {

        return Map.of(ID, id, CODE, code, BALANCE, balance);
    }

    static String unique(final String prefix) {

        return prefix + '-' + UUID.randomUUID().toString().substring(0, SUFFIX_LENGTH);
    }

    private static String field(final String json, final String marker) {

        final int start = json.indexOf(marker) + marker.length();

        return json.substring(start, json.indexOf('"', start));
    }
}
