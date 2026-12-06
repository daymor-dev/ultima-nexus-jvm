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

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end contract of the reactive predicate-driven writes on {@link Crate}: the same routes, filter
 * semantics, affected-row cap, bounds and refusals as the blocking stack's filtered writes, over a real
 * PostgreSQL through R2DBC.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class CrateFilteredWriteFT {

    /** The collection path. */
    private static final String CRATES = "/api/crates";

    /** The body-driven bulk path. */
    private static final String BULK = CRATES + "/bulk";

    /** The path of one crate. */
    private static final String BY_ID = CRATES + "/{id}";

    /** The filter query of a zone. */
    private static final String ZONE_FILTER = "?zoneEq={zone}";

    /** JSON path of the label in an answer. */
    private static final String JSON_LABEL = "$.label";

    /** JSON path of the weight in an answer. */
    private static final String JSON_WEIGHT = "$.weight";

    /** The label a replacement carries. */
    private static final String REPLACED = "replaced";

    /** The label of the replacement that leaves the weight out. */
    private static final String KEPT_WEIGHT = "kept-weight";

    /** The prefix of the labels a test seeds. */
    private static final String CRATE_PREFIX = "crate-";

    /** {@code label} body field. */
    private static final String LABEL = "label";

    /** {@code zone} body field. */
    private static final String ZONE = "zone";

    /** {@code weight} body field. */
    private static final String WEIGHT = "weight";

    /** {@code affectedRows} of the aggregate answer. */
    private static final String AFFECTED = "$.affectedRows";

    /** {@code items} envelope field. */
    private static final String ITEMS = "items";

    /** The {@code Prefer} header. */
    private static final String PREFER = "Prefer";

    /** The merge patch media type. */
    private static final MediaType MERGE_PATCH = MediaType.parseMediaType("application/merge-patch+json");

    /** The refusal of an unfiltered or over-wide write. */
    private static final int UNPROCESSABLE = 422;

    /** The refusal of an invalid body. */
    private static final int BAD_REQUEST = 400;

    /** The affected-row cap of {@link Crate}. */
    private static final int CAP = Crate.MAX_AFFECTED_ROWS;

    /** The number of crates a test seeds into its zone. */
    private static final int THREE = 3;

    /** A weight value. */
    private static final int HEAVY = 9;

    /** A weight value. */
    private static final int LIGHT = 2;

    /** How long a history revision may take to appear. */
    private static final Duration TRAIL_TIMEOUT = Duration.ofSeconds(10);

    /** The length of the random suffix that keeps a test's zone its own. */
    private static final int SUFFIX_LENGTH = 8;

    /** The random port of the booted application. */
    @LocalServerPort
    private int port;

    /** Mints the bearer tokens. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** The authenticated client. */
    private WebTestClient client;

    @BeforeEach
    void bindClient() {

        client = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
    }

    @Test
    void shouldDeleteEveryMatchingCrateAndKeepTheOthers() {

        final String zone = unique("delete");
        final List<String> ids = seed(zone, THREE);
        final String other = seed(unique("other"), 1).getFirst();

        client.delete()
            .uri(CRATES + ZONE_FILTER, zone)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(AFFECTED)
            .isEqualTo(THREE);

        ids.forEach(id -> client.get().uri(BY_ID, id).exchange().expectStatus().isNotFound());
        client.get().uri(BY_ID, other).exchange().expectStatus().isOk();
    }

    @Test
    void shouldRefuseAnUnfilteredDeleteAndWriteNothing() {

        final String id = seed(unique("guard"), 1).getFirst();

        client.delete().uri(CRATES).exchange().expectStatus().isEqualTo(UNPROCESSABLE);

        client.get().uri(BY_ID, id).exchange().expectStatus().isOk();
    }

    @Test
    void shouldRefuseTheWholeWriteWhenMoreCratesMatchThanTheCapAllows() {

        final String zone = unique("cap");
        final List<String> ids = seed(zone, CAP + 1);

        client.delete().uri(CRATES + ZONE_FILTER, zone).exchange().expectStatus().isEqualTo(UNPROCESSABLE);

        ids.forEach(id -> client.get().uri(BY_ID, id).exchange().expectStatus().isOk());
    }

    @Test
    void shouldReplaceEveryMatchingCrateKeepingItsIdentity() {

        final String zone = unique("replace");
        final List<String> ids = seed(zone, 2);

        client.put()
            .uri(CRATES + ZONE_FILTER, zone)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(LABEL, REPLACED, ZONE, zone, WEIGHT, HEAVY))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(AFFECTED)
            .isEqualTo(2);

        ids.forEach(id -> client.get()
            .uri(BY_ID, id)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.id")
            .isEqualTo(id)
            .jsonPath(JSON_LABEL)
            .isEqualTo(REPLACED)
            .jsonPath(JSON_WEIGHT)
            .isEqualTo(HEAVY));
    }

    @Test
    void shouldKeepTheCurrentValueOfAnAttributeTheTemplateLeavesOutWhenAskedToDefaultMissing() {

        final String zone = unique("missing");
        final String id = seed(zone, 1).getFirst();

        client.put()
            .uri(CRATES + ZONE_FILTER, zone)
            .header(PREFER, "missing=default")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(LABEL, KEPT_WEIGHT, ZONE, zone))
            .exchange()
            .expectStatus()
            .isOk();

        client.get()
            .uri(BY_ID, id)
            .exchange()
            .expectBody()
            .jsonPath(JSON_LABEL)
            .isEqualTo(KEPT_WEIGHT)
            .jsonPath(JSON_WEIGHT)
            .isEqualTo(LIGHT);
    }

    @Test
    void shouldPatchEveryMatchingCrateWithOneDocument() {

        final String zone = unique("patch");
        final List<String> ids = seed(zone, 2);

        client.patch()
            .uri(CRATES + ZONE_FILTER, zone)
            .contentType(MERGE_PATCH)
            .bodyValue(Map.of(WEIGHT, HEAVY))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(AFFECTED)
            .isEqualTo(2);

        ids.forEach(id -> client.get()
            .uri(BY_ID, id)
            .exchange()
            .expectBody()
            .jsonPath(JSON_WEIGHT)
            .isEqualTo(HEAVY)
            .jsonPath(JSON_LABEL)
            .value(label -> assertThat(label).asString().startsWith(CRATE_PREFIX)));
    }

    @Test
    void shouldWriteOnlyTheFirstCratesInTheRequestedOrderWhenBounded() {

        final String zone = unique("bound");
        final List<String> ids = seed(zone, THREE);

        client.patch()
            .uri(CRATES + "?zoneEq={zone}&limit=1&order=label", zone)
            .contentType(MERGE_PATCH)
            .bodyValue(Map.of(WEIGHT, HEAVY))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(AFFECTED)
            .isEqualTo(1);

        client.get().uri(BY_ID, ids.get(0)).exchange().expectBody().jsonPath(JSON_WEIGHT).isEqualTo(HEAVY);
        client.get().uri(BY_ID, ids.get(1)).exchange().expectBody().jsonPath(JSON_WEIGHT).isEqualTo(LIGHT);
    }

    @Test
    void shouldReportWhatTheDryRunWouldWriteAndWriteNothing() {

        final String zone = unique("dry");
        final List<String> ids = seed(zone, 2);

        client.delete()
            .uri(CRATES + ZONE_FILTER + "&dryRun=true", zone)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(AFFECTED)
            .isEqualTo(2);

        ids.forEach(id -> client.get().uri(BY_ID, id).exchange().expectStatus().isOk());
    }

    @Test
    void shouldRefuseTheReplacementEntityValidationRejects() {

        final String zone = unique("invalid");
        final String id = seed(zone, 1).getFirst();

        client.put()
            .uri(CRATES + ZONE_FILTER, zone)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(LABEL, "", ZONE, zone))
            .exchange()
            .expectStatus()
            .isEqualTo(BAD_REQUEST);

        client.get().uri(BY_ID, id).exchange().expectBody().jsonPath(JSON_LABEL).isEqualTo(CRATE_PREFIX + "0");
    }

    @Test
    void shouldRecordOneRevisionForEveryCrateTheFilteredWriteTouches() {

        final String zone = unique("history");
        final String id = seed(zone, 1).getFirst();

        client.patch()
            .uri(CRATES + ZONE_FILTER, zone)
            .contentType(MERGE_PATCH)
            .bodyValue(Map.of(WEIGHT, HEAVY))
            .exchange()
            .expectStatus()
            .isOk();

        Awaitility.await()
            .atMost(TRAIL_TIMEOUT)
            .untilAsserted(() -> client.get()
                .uri(BY_ID + "/history", id)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(new ParameterizedTypeReference<List<Map<String, Object>>>() {})
                .value(trail -> assertThat(trail).as("the create and the filtered patch").hasSize(2)));
    }

    private List<String> seed(final String zone, final int count) {

        final List<Map<String, Object>> crates = new ArrayList<>();

        for (int index = 0; index < count; index++) {

            crates.add(Map.of(LABEL, CRATE_PREFIX + index, ZONE, zone, WEIGHT, LIGHT));
        }
        final Map<String,
            Object> answer = client.post()
                .uri(BULK)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of(ITEMS, crates))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                .returnResult()
                .getResponseBody();
        assertThat(answer).isNotNull();
        final List<Map<String, Object>> outcomes = outcomesOf(answer);
        return outcomes.stream().map(CrateFilteredWriteFT::idOf).toList();
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> outcomesOf(final Map<String, Object> answer) {

        return (List<Map<String, Object>>) answer.get("outcomes");
    }

    @SuppressWarnings("unchecked")
    private static String idOf(final Map<String, Object> outcome) {

        return String.valueOf(((Map<String, Object>) outcome.get("item")).get("id"));
    }

    private static String unique(final String prefix) {

        return prefix + '-' + UUID.randomUUID().toString().substring(0, SUFFIX_LENGTH);
    }
}
