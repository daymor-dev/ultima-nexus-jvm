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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancy;

import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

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

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Functional test proving a background job runs under the tenant that enqueued it: the digest a tenant asks for
 * reads that tenant's note, a digest another tenant asks for of the same note finds nothing, and one tenant never
 * reads another's job.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(PostgresContainerTestConfig.class)
// The framework's filter chain is on by default and ends in anyRequest().authenticated().
// Nothing in this application is secured, so there is no rule for it to enforce and leaving it
// on would serve every endpoint behind a credential this test has none of.
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class NoteDigestTenantFT {

    /** The tenant header the runtime resolves the active tenant from. */
    private static final String TENANT_HEADER = "X-Tenant-Id";

    /** The tenant owning the note. */
    private static final String ACME = "acme";

    /** Another tenant. */
    private static final String GLOBEX = "globex";

    /** The words of the note the digest reads. */
    private static final int WORDS = 3;

    /**
     * The path asking for a note's digest: the controller is an application REST controller, so it mounts under the
     * API prefix ({@code ultima-nexus.web.api-prefix}, {@code /api} by default) like the generated ones. Without the
     * prefix no handler matches and the frontend's catch-all answers the request with its page.
     */
    private static final String DIGEST_PATH = "/api/note-digests/";

    /** The path reading one digest job. */
    private static final String JOB_PATH = DIGEST_PATH + "jobs/";

    /** The longest a digest may take to run. */
    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    /** A JSON object body. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {
            // Captures the generic type.
        };

    /** The REST client bound to the running server. */
    @Autowired
    private RestTestClient client;

    /** What each digest saw. */
    @Autowired
    private NoteDigests digests;

    private UUID createNote(final String text) {

        final Map<String,
            Object> created = client.post()
                .uri("/api/notes")
                .header(TENANT_HEADER, ACME)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("text", text))
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        return UUID.fromString(String.valueOf(Objects.requireNonNull(created).get("id")));
    }

    private String askForDigest(final String tenant, final UUID note) {

        final Map<String,
            Object> accepted = client.post()
                .uri(DIGEST_PATH + note)
                .header(TENANT_HEADER, tenant)
                .exchange()
                .expectStatus()
                .isAccepted()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        return String.valueOf(Objects.requireNonNull(accepted).get("jobId"));
    }

    private NoteDigests.Digest awaitDigest(final String jobId) {

        return await().atMost(TIMEOUT).until(() -> digests.of(jobId).orElse(null), Objects::nonNull);
    }

    @Test
    void shouldDigestTheNoteUnderTheTenantThatAskedWhenTheJobRuns() {

        final UUID note = createNote("three words here");

        final NoteDigests.Digest digest = awaitDigest(askForDigest(ACME, note));

        assertThat(digest.tenant()).isEqualTo(ACME);
        assertThat(digest.words()).isEqualTo(WORDS);
    }

    @Test
    void shouldFindNothingWhenAnotherTenantAsksForTheDigestOfTheNote() {

        final UUID note = createNote("not yours");

        final NoteDigests.Digest digest = awaitDigest(askForDigest(GLOBEX, note));

        assertThat(digest.tenant()).isEqualTo(GLOBEX);
        assertThat(digest.words()).isEqualTo(NoteDigests.NOT_FOUND);
    }

    @Test
    void shouldAnswerTheJobOnlyToTheTenantThatEnqueuedIt() {

        final String jobId = askForDigest(ACME, createNote("mine only"));
        awaitDigest(jobId);

        client.get().uri(JOB_PATH + jobId).header(TENANT_HEADER, ACME).exchange().expectStatus().isOk();
        client.get().uri(JOB_PATH + jobId).header(TENANT_HEADER, GLOBEX).exchange().expectStatus().isNotFound();
    }
}
