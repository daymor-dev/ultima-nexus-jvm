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

package dev.daymor.ultimanexus.jvm.example.spring.security.history;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test for the generated {@code @History} audit
 * trail.
 *
 * <p>
 * Creates a ledger, updates it twice, then reads the trail back over HTTP
 * and asserts that every committed write left exactly one revision, that
 * the revisions are returned newest-first, and that a single past
 * revision is fetchable and still holds the value that was current when
 * it was recorded. That last assertion is the point of the whole feature:
 * the entity itself only knows its present state, while the trail
 * remembers what it used to be.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerTestConfig.class)
@AutoConfigureRestTestClient
// The framework's filter chain is on by default and ends in anyRequest().authenticated().
// Nothing in this application is secured, so there is no rule for it to enforce and leaving it
// on would serve every endpoint behind a credential this test has none of.
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class LedgerHistoryFT {

    /** The name of the reference field, in request bodies and recorded state. */
    private static final String REFERENCE_FIELD = "reference";

    /** The name of the balance field, in request bodies and recorded state. */
    private static final String BALANCE_FIELD = "balance";

    /** The base path the {@code Ledger} entity is exposed at. */
    private static final String PATH = "/api/ledgers";

    /** The reference the created ledger carries. */
    private static final String REFERENCE = "ACC-1001";

    /** The balance the ledger is created with. */
    private static final String INITIAL_BALANCE = "100.00";

    /** The balance the ledger is first updated to. */
    private static final String SECOND_BALANCE = "250.00";

    /** The balance the ledger is last updated to. */
    private static final String THIRD_BALANCE = "375.50";

    /** The number of revisions three committed writes must leave. */
    private static final int EXPECTED_REVISIONS = 3;

    /** The HTTP test client bound to the running server. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldRecordOneRevisionPerCommittedWriteWhenEntityIsAudited() {

        // Arrange
        final String id = createLedger();
        updateBalance(id, SECOND_BALANCE);
        updateBalance(id, THIRD_BALANCE);

        // Act
        final List<Map<String, Object>> trail = readTrail(id);

        // Assert
        assertThat(trail).hasSize(EXPECTED_REVISIONS);
    }

    @Test
    void shouldReturnNewestRevisionFirstWhenTrailIsRead() {

        // Arrange
        final String id = createLedger();
        updateBalance(id, SECOND_BALANCE);

        // Act
        final List<Map<String, Object>> trail = readTrail(id);

        // Assert
        assertThat(revisionNumbersOf(trail)).containsExactly(2L, 1L);
    }

    @Test
    void shouldRecordWhoAndWhenAlongsideTheStateWhenRevisionIsRecorded() {

        // Arrange
        final String id = createLedger();

        // Act
        final Map<String, Object> creation = readTrail(id).getFirst();

        // Assert
        assertThat(creation).containsEntry("kind", "CREATED").containsKey("changedAt");
        assertThat(stateOf(creation)).containsEntry(REFERENCE_FIELD, REFERENCE);
    }

    @Test
    void shouldStillHoldThePastValueWhenOneRevisionIsFetched() {

        // Arrange
        final String id = createLedger();
        updateBalance(id, SECOND_BALANCE);

        // Act
        final Map<String, Object> creation = readRevision(id, 1L);

        // Assert
        assertThat(String.valueOf(stateOf(creation).get(BALANCE_FIELD))).startsWith("100");
    }

    @Test
    void shouldReturnNotFoundWhenRevisionWasNeverRecorded() {

        // Arrange
        final String id = createLedger();

        // Act + Assert
        client.get().uri(PATH + "/" + id + "/history/99").exchange().expectStatus().isEqualTo(HttpStatus.NOT_FOUND);
    }

    private String createLedger() {

        final Map<?,
            ?> created = client.post()
                .uri(PATH)
                .body(Map.of(REFERENCE_FIELD, REFERENCE, BALANCE_FIELD, INITIAL_BALANCE))
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(Map.class)
                .returnResult()
                .getResponseBody();
        assertThat(created).isNotNull();
        return String.valueOf(created.get("id"));
    }

    private void updateBalance(final String id, final String balance) {

        client.put()
            .uri(PATH + "/" + id)
            .body(Map.of("id", id, REFERENCE_FIELD, REFERENCE, BALANCE_FIELD, balance))
            .exchange()
            .expectStatus()
            .isOk();
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> readTrail(final String id) {

        final List<?> trail = client.get()
            .uri(PATH + "/" + id + "/history")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(List.class)
            .returnResult()
            .getResponseBody();
        assertThat(trail).isNotNull();
        return (List<Map<String, Object>>) trail;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> readRevision(final String id, final long revision) {

        final Map<?,
            ?> found = client.get()
                .uri(PATH + "/" + id + "/history/" + revision)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(Map.class)
                .returnResult()
                .getResponseBody();
        assertThat(found).isNotNull();
        return (Map<String, Object>) found;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> stateOf(final Map<String, Object> revision) {

        return (Map<String, Object>) revision.get("state");
    }

    private static List<Long> revisionNumbersOf(final List<Map<String, Object>> trail) {

        return trail.stream().map(revision -> Long.valueOf(String.valueOf(revision.get("revision")))).toList();
    }
}
