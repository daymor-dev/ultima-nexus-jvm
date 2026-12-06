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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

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
 * End-to-end contract of the reactive named projection on the owned {@link Locker}: the slim {@link LockerSummary}
 * view is served per courier, never leaks another courier's row, never carries a field outside the projection, and
 * stays behind the entity's read role.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class, CourierFixtures.class
})
class LockerProjectionFT {

    /** The bulk path the lockers are seeded through. */
    private static final String BULK = "/api/lockers/bulk";

    /** The projected collection path with the zone filter. */
    private static final String SUMMARIES_IN_ZONE = "/api/lockers/summaries?zoneEq={zone}&size=50";

    /** The projected collection path. */
    private static final String SUMMARIES = "/api/lockers/summaries";

    /** The projected by-id path. */
    private static final String SUMMARY = "/api/lockers/{id}/summary";

    /** The label of the seeded lockers, per courier. */
    private static final String LABEL_PREFIX = "summary-";

    /** {@code label} body field. */
    private static final String LABEL = "label";

    /** {@code zone} body field. */
    private static final String ZONE = "zone";

    /** {@code owner} body field. */
    private static final String OWNER = "owner";

    /** {@code id} body field. */
    private static final String ID = "id";

    /** The first courier. */
    private static final String ALICE = "projection-courier-alice";

    /** The second courier. */
    private static final String BOB = "projection-courier-bob";

    /** A caller signed in without the read role. */
    private static final String VISITOR = "VISITOR";

    /** The length of the random suffix that keeps a test's zone its own. */
    private static final int SUFFIX_LENGTH = 8;

    /** The most pages a cursor walk may take before the test gives up. */
    private static final int MAX_CURSOR_PAGES = 6;

    /** The rows the second courier holds in the total test. */
    private static final int OTHER_ROWS = 3;

    /** {@code content} of a page. */
    private static final String CONTENT = "content";

    /** The base URL of the running server. */
    private static final String LOCALHOST = "http://localhost:";

    /** The page size of the paged walk. */
    private static final int PAGE_SIZE = 2;

    /** The couriers' clients. */
    @Autowired
    private CourierFixtures couriers;

    /** The minter of the callers' tokens. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** The port the server listens on. */
    @LocalServerPort
    private int port;

    @Test
    void shouldServeOnlyTheCallersOwnLockersInThePage() {

        final String zone = unique("page");
        seed(ALICE, zone, 2);
        seed(BOB, zone, 1);

        final List<Map<String, Object>> content = pageOf(ALICE, SUMMARIES_IN_ZONE, zone);

        assertThat(content).hasSize(2).allSatisfy(row -> assertThat((String) row.get(LABEL)).startsWith(LABEL_PREFIX));
    }

    @Test
    void shouldCarryNoFieldOutsideTheProjection() {

        final String zone = unique("fields");
        final String id = seed(ALICE, zone, 1).getFirst();

        couriers.clientFor(ALICE)
            .get()
            .uri(SUMMARY, id)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.id")
            .isEqualTo(id)
            .jsonPath("$.label")
            .isEqualTo(LABEL_PREFIX + "0")
            .jsonPath("$.zone")
            .doesNotExist()
            .jsonPath("$.owner")
            .doesNotExist();
        assertThat(pageOf(ALICE, SUMMARIES_IN_ZONE, zone))
            .allSatisfy(row -> assertThat(row).doesNotContainKeys(ZONE, OWNER));
    }

    @Test
    void shouldAnswerNotFoundWhenTheLockerBelongsToAnotherCourier() {

        final String zone = unique("foreign");
        final String bobs = seed(BOB, zone, 1).getFirst();

        couriers.clientFor(ALICE).get().uri(SUMMARY, bobs).exchange().expectStatus().isNotFound();
        couriers.clientFor(BOB).get().uri(SUMMARY, bobs).exchange().expectStatus().isOk();
    }

    @Test
    void shouldCountOnlyTheCallersOwnLockersWhenTotalRequested() {

        final String zone = unique("total");
        seed(ALICE, zone, 2);
        seed(BOB, zone, OTHER_ROWS);

        couriers.clientFor(ALICE)
            .get()
            .uri(SUMMARIES_IN_ZONE + "&total=true", zone)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.totalElementsOrNull")
            .isEqualTo(2);
    }

    @Test
    void shouldWalkOnlyTheCallersOwnLockersWhenScrollingByCursor() {

        final String zone = unique("cursor");
        final int rows = PAGE_SIZE + 1;
        final List<String> alices = seed(ALICE, zone, rows);
        seed(BOB, zone, rows);

        assertThat(walkByCursor(ALICE, zone)).containsExactlyInAnyOrderElementsOf(alices);
    }

    @Test
    void shouldAnswerUnauthorizedWhenNobodyIsSignedIn() {

        WebTestClient.bindToServer()
            .baseUrl(LOCALHOST + port)
            .build()
            .get()
            .uri(SUMMARIES)
            .exchange()
            .expectStatus()
            .isUnauthorized();
    }

    @Test
    void shouldAnswerForbiddenWhenTheCallerLacksTheReadRole() {

        final WebTestClient visitor = WebTestClient.bindToServer()
            .baseUrl(LOCALHOST + port)
            .defaultHeader("Authorization", "Bearer " + jwtTestFactory.mintForSubject(ALICE, VISITOR))
            .build();

        visitor.get().uri(SUMMARIES).exchange().expectStatus().isForbidden();
        visitor.get().uri(SUMMARY, UUID.randomUUID()).exchange().expectStatus().isForbidden();
    }

    private List<String> walkByCursor(final String courier, final String zone) {

        final List<String> ids = new ArrayList<>();
        String after = "";

        for (int page = 0; page < MAX_CURSOR_PAGES; page++) {

            final Map<String, Object> body = bodyOf(courier,
                SUMMARIES + "?zoneEq={zone}&cursor=true&size=" + PAGE_SIZE + "&sort=label,asc" + after, zone);
            final List<Map<String, Object>> rows = rowsOf(body, CONTENT);
            rows.forEach(row -> ids.add(String.valueOf(row.get(ID))));

            if (rows.size() < PAGE_SIZE) {

                return ids;
            }
            final List<Map<String, Object>> cursors = rowsOf(body, "cursors");
            after = "&after=" + cursors.getLast().get("token");
        }
        throw new AssertionError("the cursor walk did not end within " + MAX_CURSOR_PAGES + " pages");
    }

    private List<Map<String, Object>> pageOf(final String courier, final String path, final String zone) {

        return rowsOf(bodyOf(courier, path, zone), CONTENT);
    }

    private Map<String, Object> bodyOf(final String courier, final String path, final String zone) {

        return couriers.clientFor(courier)
            .get()
            .uri(path, zone)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
            .returnResult()
            .getResponseBody();
    }

    private List<String> seed(final String courier, final String zone, final int count) {

        final List<Map<String, Object>> lockers = new ArrayList<>();

        for (int index = 0; index < count; index++) {

            lockers.add(Map.of(LABEL, LABEL_PREFIX + index, ZONE, zone));
        }
        final Map<String,
            Object> answer = couriers.clientFor(courier)
                .post()
                .uri(BULK)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("items", lockers))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                .returnResult()
                .getResponseBody();
        assertThat(answer).isNotNull();
        return outcomesOf(answer).stream().map(LockerProjectionFT::idOf).toList();
    }

    private static List<Map<String, Object>> outcomesOf(final Map<String, Object> answer) {

        return rowsOf(answer, "outcomes");
    }

    private static String idOf(final Map<String, Object> outcome) {

        return String.valueOf(mapOf(outcome, "item").get(ID));
    }

    private static String unique(final String prefix) {

        return prefix + "-" + UUID.randomUUID().toString().substring(0, SUFFIX_LENGTH);
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> rowsOf(final Map<String, Object> body, final String key) {

        return (List<Map<String, Object>>) body.get(key);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> mapOf(final Map<String, Object> body, final String key) {

        return (Map<String, Object>) body.get(key);
    }
}
