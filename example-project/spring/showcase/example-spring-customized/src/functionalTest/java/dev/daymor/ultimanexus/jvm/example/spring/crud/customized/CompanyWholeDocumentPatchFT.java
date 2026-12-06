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
 * End-to-end functional coverage of the RFC 6902 JSON Patch whole-
 * document and structural {@code op:test} preconditions that the
 * pure-annotation test generator cannot synthesize black-box — a
 * root-pointer {@code replace} / {@code test} needs a complete entity
 * representation, and an {@code op:test} on an embeddable or scalar
 * collection must match the exact seeded structure. These cases live
 * here, against the customized {@link Company} (whose
 * {@code @GenerateDto(NONE)} response mirrors the record), because the
 * annotation example carries no hand-written functional tests.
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
class CompanyWholeDocumentPatchFT {

    /** HTTP base path for the generated controller. */
    private static final String COMPANIES_PATH = "/api/companies";

    /** Single-resource path template. */
    private static final String COMPANIES_BY_ID = COMPANIES_PATH + "/{id}";

    /** RFC 6902 JSON Patch media type. */
    private static final MediaType JSON_PATCH_TYPE = MediaType.parseMediaType("application/json-patch+json");

    /** HTTP 400 status returned by a failed precondition. */
    private static final int HTTP_BAD_REQUEST = 400;

    /** Seed company name. */
    private static final String SEED_NAME = "Acme";

    /** Seed status enum literal. */
    private static final String SEED_STATUS = "ACTIVE";

    /** Replacement company name used by the root-pointer replace case. */
    private static final String NEW_NAME = "Globex";

    /** Seed street. */
    private static final String SEED_STREET = "Main Street";

    /** Seed city. */
    private static final String SEED_CITY = "Springfield";

    /** Seed zip code. */
    private static final String SEED_ZIP = "00001";

    /** First seeded alias. */
    private static final String ALIAS_A = "alpha";

    /** Second seeded alias. */
    private static final String ALIAS_B = "bravo";

    /** JSON-path expression for the response name. */
    private static final String NAME_FIELD = "$.name";

    /** RFC 6902 {@code op} key. */
    private static final String OP_KEY = "op";

    /** RFC 6902 {@code path} key. */
    private static final String PATH_KEY = "path";

    /** RFC 6902 {@code value} key. */
    private static final String VALUE_KEY = "value";

    /** RFC 6902 {@code test} verb. */
    private static final String OP_TEST = "test";

    /** Root pointer. */
    private static final String ROOT = "";

    /** {@code name} field name. */
    private static final String NAME = "name";

    /** {@code status} field name. */
    private static final String STATUS = "status";

    /** {@code address} embeddable field name. */
    private static final String ADDRESS = "address";

    /** {@code street} sub-field name. */
    private static final String STREET = "street";

    /** {@code city} sub-field name. */
    private static final String CITY = "city";

    /** {@code zipCode} sub-field name. */
    private static final String ZIP_CODE = "zipCode";

    /** {@code aliases} pointer. */
    private static final String ALIASES_POINTER = "/aliases";

    /** {@code address} pointer. */
    private static final String ADDRESS_POINTER = "/address";

    /** The injected web client. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldReplaceWholeEntityAtRootPointerUnderJsonPatch() {

        final String id = seedCompany();

        patch(id,
            List.of(Map.of(OP_KEY, "replace", PATH_KEY, ROOT, VALUE_KEY,
                Map.of(NAME, NEW_NAME, STATUS, SEED_STATUS, ADDRESS,
                    Map.of(STREET, SEED_STREET, CITY, SEED_CITY, ZIP_CODE, SEED_ZIP)))))
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(NAME_FIELD)
            .isEqualTo(NEW_NAME);
    }

    @Test
    void shouldFailWholeEntityTestAtRootPointerWhenWireDiffersUnderJsonPatch() {

        final String id = seedCompany();

        patch(id,
            List.of(Map.of(OP_KEY, OP_TEST, PATH_KEY, ROOT, VALUE_KEY,
                Map.of(NAME, "Wrong Name", STATUS, SEED_STATUS, ADDRESS,
                    Map.of(STREET, SEED_STREET, CITY, SEED_CITY, ZIP_CODE, SEED_ZIP)))))
            .expectStatus()
            .isEqualTo(HTTP_BAD_REQUEST);
    }

    @Test
    void shouldFailWholeEntityTestAtRootPointerWhenKeysDifferUnderJsonPatch() {

        final String id = seedCompany();

        patch(id, List.of(Map.of(OP_KEY, OP_TEST, PATH_KEY, ROOT, VALUE_KEY, Map.of(NAME, SEED_NAME)))).expectStatus()
            .isEqualTo(HTTP_BAD_REQUEST);
    }

    @Test
    void shouldSucceedTestOnWholeEmbeddableUnderJsonPatch() {

        final String id = seedCompany();

        patch(id, List.of(Map.of(OP_KEY, OP_TEST, PATH_KEY, ADDRESS_POINTER, VALUE_KEY,
            Map.of(STREET, SEED_STREET, CITY, SEED_CITY, ZIP_CODE, SEED_ZIP)))).expectStatus().isOk();
    }

    @Test
    void shouldSucceedTestOnListEqualityUnderJsonPatch() {

        final String id = seedCompany();

        patch(id, List.of(Map.of(OP_KEY, OP_TEST, PATH_KEY, ALIASES_POINTER, VALUE_KEY, List.of(ALIAS_A, ALIAS_B))))
            .expectStatus()
            .isOk();
    }

    @Test
    void shouldFailTestOnListLengthMismatchUnderJsonPatch() {

        final String id = seedCompany();

        patch(id, List.of(Map.of(OP_KEY, OP_TEST, PATH_KEY, ALIASES_POINTER, VALUE_KEY, List.of(ALIAS_A))))
            .expectStatus()
            .isEqualTo(HTTP_BAD_REQUEST);
    }

    private RestTestClient.ResponseSpec patch(final String id, final List<Map<String, Object>> operations) {

        return client.patch().uri(COMPANIES_BY_ID, id).contentType(JSON_PATCH_TYPE).body(operations).exchange();
    }

    private String seedCompany() {

        final byte[] response = client.post()
            .uri(COMPANIES_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of(NAME, SEED_NAME, STATUS, SEED_STATUS, ADDRESS,
                Map.of(STREET, SEED_STREET, CITY, SEED_CITY, ZIP_CODE, SEED_ZIP), "aliases", List.of(ALIAS_A, ALIAS_B)))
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
