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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the server half of batch sync and queued links over HTTP against the running application.
 *
 * <p>
 * The generated offline repository sends a run of queued creates to {@code POST /bulk}, naming every item with the
 * identity it was queued under, and reads one outcome per item back; and it replays a queued link or unlink on the
 * relationship's own endpoints. These cases pin both contracts on the generated endpoints, so the client's batch and
 * link handling rests on a server that answers the way the client reads it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=true")
@ActiveProfiles("test")
class OfflineBatchAndLinkFT {

    /** The roles that may read and write. */
    private static final String[] AGENT_ROLES = {
        "REPORTER", "AGENT"
    };

    /** The bulk create endpoint of the play events. */
    private static final String PLAY_BULK = "/api/play-events/bulk";

    /** The folders endpoint. */
    private static final String FOLDERS = "/api/folders";

    /** The badges endpoint. */
    private static final String BADGES = "/api/badges";

    /** The key of a play event's track. */
    private static final String TRACK = "track";

    /** The first name sent with an item. */
    private static final String LOCAL_1 = "local-1";

    /** The second name sent with an item. */
    private static final String LOCAL_2 = "local-2";

    /** The path segment between a folder and a linked badge. */
    private static final String BADGE_SEGMENT = "/badges/";

    /** The key an answered row carries its identifier under. */
    private static final String ID = "id";

    /** The key of the items of a bulk request and of the outcomes of its answer. */
    private static final String ITEMS = "items";

    /** The key the caller's names for the items travel under. */
    private static final String CLIENT_IDS = "clientIds";

    /** The key of the per-item outcomes. */
    private static final String OUTCOMES = "outcomes";

    /** The key of an outcome's echo of the caller's name. */
    private static final String CLIENT_ID = "clientId";

    /** The key of a row's name. */
    private static final String NAME = "name";

    /** Types a JSON object body. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {

        };

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    /** Mints a bearer token for any subject and roles. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    @Test
    void shouldAnswerOneOutcomePerItemEchoingTheNamesAndTheIdentitiesTheServerGave() {

        final Map<String, Object> answer = post(PLAY_BULK, Map.of(ITEMS,
            List.of(Map.of(TRACK, "so-what"), Map.of(TRACK, "blue-in-green")), CLIENT_IDS, List.of(LOCAL_1, LOCAL_2)));

        final List<Map<String, Object>> outcomes = outcomesOf(answer);

        assertThat(outcomes).hasSize(2);
        assertThat(outcomes).extracting(outcome -> outcome.get(CLIENT_ID)).containsExactly(LOCAL_1, LOCAL_2);
        assertThat(outcomes).extracting(outcome -> outcome.get("status")).containsOnly("CREATED");
        assertThat(outcomes).allSatisfy(outcome -> assertThat(itemOf(outcome)).containsKey(ID));
    }

    @Test
    void shouldLinkAndUnlinkBadgeOnTheRelationshipEndpoints() {

        final String folder = idOf(post(FOLDERS, Map.of(NAME, "favourites")));
        final String badge = idOf(post(BADGES, Map.of(NAME, "gold")));
        final String link = FOLDERS + "/" + folder + BADGE_SEGMENT + badge;

        agent().put().uri(link).exchange().expectStatus().is2xxSuccessful();
        agent().head().uri(link).exchange().expectStatus().is2xxSuccessful();

        agent().delete().uri(link).exchange().expectStatus().is2xxSuccessful();
        agent().head().uri(link).exchange().expectStatus().isNotFound();
    }

    @Test
    void shouldAcceptTheSameLinkTwiceBecauseReplayedQueueSendsItAgain() {

        final String folder = idOf(post(FOLDERS, Map.of(NAME, "twice")));
        final String badge = idOf(post(BADGES, Map.of(NAME, "silver")));
        final String link = FOLDERS + "/" + folder + BADGE_SEGMENT + badge;

        agent().put().uri(link).exchange().expectStatus().is2xxSuccessful();

        agent().put().uri(link).exchange().expectStatus().is2xxSuccessful();
    }

    @Test
    void shouldListLinkedBadgesOnTheFirstPage() {

        final String folder = idOf(post(FOLDERS, Map.of(NAME, "readable")));
        final String badge = idOf(post(BADGES, Map.of(NAME, "bronze")));
        agent().put().uri(FOLDERS + "/" + folder + BADGE_SEGMENT + badge).exchange().expectStatus().is2xxSuccessful();

        assertThat(badgePage(folder, 1)).extracting(row -> String.valueOf(row.get(ID))).containsExactly(badge);
    }

    @Test
    void shouldEndLinkedBadgesReadWithEmptyPage() {

        final String folder = idOf(post(FOLDERS, Map.of(NAME, "short")));
        final String badge = idOf(post(BADGES, Map.of(NAME, "tin")));
        agent().put().uri(FOLDERS + "/" + folder + BADGE_SEGMENT + badge).exchange().expectStatus().is2xxSuccessful();

        assertThat(badgePage(folder, 2)).isEmpty();
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> badgePage(final String folder, final int page) {

        final Map<String,
            Object> answer = agent().get()
                .uri(FOLDERS + "/" + folder + "/badges?page=" + page + "&size=10")
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(answer).isNotNull();

        return (List<Map<String, Object>>) answer.get("content");
    }

    private Map<String, Object> post(final String path, final Map<String, Object> body) {

        final Map<String,
            Object> answer = agent().post()
                .uri(path)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(answer).isNotNull();

        return answer;
    }

    private static String idOf(final Map<String, Object> row) {

        return String.valueOf(row.get(ID));
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> outcomesOf(final Map<String, Object> answer) {

        return (List<Map<String, Object>>) answer.get(OUTCOMES);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> itemOf(final Map<String, Object> outcome) {

        return (Map<String, Object>) outcome.get("item");
    }

    private RestTestClient agent() {

        return client.mutate()
            .defaultHeader("Authorization", "Bearer " + jwtTestFactory.mintForRoles(AGENT_ROLES))
            .build();
    }
}
