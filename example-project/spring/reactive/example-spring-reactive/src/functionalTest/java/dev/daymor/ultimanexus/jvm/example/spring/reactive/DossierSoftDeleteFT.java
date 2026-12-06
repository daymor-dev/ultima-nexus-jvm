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

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test of the soft delete and restore of a reactive entity, against a real PostgreSQL through
 * the generated WebFlux controller, reactive service and R2DBC adapter.
 *
 * <p>
 * The cases decide what a soft delete promises: the row is hidden from every read (by id, the filtered count) but
 * kept, listed in the trash and restorable; deleting or restoring what is not in the matching state is
 * {@code 404}; and a write to a hidden row neither reaches it nor brings it back.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class DossierSoftDeleteFT {

    /** The base path the {@code Dossier} entity is exposed at. */
    private static final String PATH = "/api/dossiers";

    /** The trash listing. */
    private static final String TRASH_PATH = PATH + "/deleted";

    /** The suffix naming the dossier a restore keeps. */
    private static final String KEEP = "-keep";

    /** The suffix naming the dossier a refused write must not change. */
    private static final String ORIGINAL = "-original";

    /** The title property of the request and response bodies. */
    private static final String TITLE = "title";

    /** The identifier property of the response body. */
    private static final String ID = "id";

    /** The path template of a dossier addressed by id. */
    private static final String BY_ID = PATH + "/{id}";

    /** The path template of the restore of a dossier addressed by id. */
    private static final String RESTORE = BY_ID + "/restore";

    /** The body type of a JSON object. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {};

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Mints the bearer token every request needs. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** The reactive HTTP test client bound to the running server. */
    private WebTestClient client;

    @BeforeEach
    void bindClient() {

        client = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
    }

    @Test
    void shouldHideDossierFromReadsWhenDeleted() {

        final String prefix = unique();
        final String id = create(prefix + "-a");
        create(prefix + "-b");
        assertThat(count(prefix)).as("both dossiers are counted").isEqualTo(2L);

        client.delete().uri(BY_ID, id).exchange().expectStatus().isNoContent();

        client.get().uri(BY_ID, id).exchange().expectStatus().isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(count(prefix)).as("the hidden dossier is no longer counted").isEqualTo(1L);
    }

    @Test
    void shouldListDeletedDossierInTheTrashAndNotTheLiveOnes() {

        final String prefix = unique();
        final String deleted = create(prefix + "-deleted");
        final String live = create(prefix + "-live");

        client.delete().uri(BY_ID, deleted).exchange().expectStatus().isNoContent();

        assertThat(trashIds()).as("the trash lists the deleted dossier only").contains(deleted).doesNotContain(live);
    }

    @Test
    void shouldShowDossierAgainWhenRestored() {

        final String prefix = unique();
        final String id = create(prefix + KEEP);
        client.delete().uri(BY_ID, id).exchange().expectStatus().isNoContent();

        client.post().uri(RESTORE, id).exchange().expectStatus().isNoContent();

        client.get()
            .uri(BY_ID, id)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$." + TITLE)
            .isEqualTo(prefix + KEEP);
        assertThat(count(prefix)).as("the restored dossier is counted again").isEqualTo(1L);
        assertThat(trashIds()).as("the trash no longer holds it").doesNotContain(id);
    }

    @Test
    void shouldAnswerNotFoundWhenDeletingDossierAlreadyDeleted() {

        final String id = create(unique());
        client.delete().uri(BY_ID, id).exchange().expectStatus().isNoContent();

        client.delete().uri(BY_ID, id).exchange().expectStatus().isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void shouldAnswerNotFoundWhenRestoringDossierThatIsNotDeletedOrUnknown() {

        final String live = create(unique());

        client.post().uri(RESTORE, live).exchange().expectStatus().isEqualTo(HttpStatus.NOT_FOUND);
        client.post().uri(RESTORE, UUID.randomUUID()).exchange().expectStatus().isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void shouldNotReachOrResurrectDossierWhenWrittenWhileDeleted() {

        final String prefix = unique();
        final String id = create(prefix + ORIGINAL);
        client.delete().uri(BY_ID, id).exchange().expectStatus().isNoContent();

        client.put()
            .uri(BY_ID, id)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(TITLE, prefix + "-rewritten"))
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.NOT_FOUND);

        client.get().uri(BY_ID, id).exchange().expectStatus().isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(trashEntry(id)).as("the hidden row is untouched by the refused write")
            .containsEntry(TITLE, prefix + ORIGINAL);
    }

    @Test
    void shouldSoftDeleteEveryRowOfBulkDeleteAndKeepThemRestorable() {

        final String prefix = unique();
        final String first = create(prefix + "-a");
        final String second = create(prefix + "-b");

        client.method(HttpMethod.DELETE)
            .uri(PATH + "/bulk")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of("items", List.of(first, second)))
            .exchange()
            .expectStatus()
            .isOk();

        assertThat(count(prefix)).as("the bulk delete hid both rows from every read").isZero();
        assertThat(trashIds()).as("a hard delete would leave nothing to list").contains(first, second);

        client.post().uri(RESTORE, first).exchange().expectStatus().isNoContent();
        assertThat(count(prefix)).as("a row of the bulk delete is restorable").isEqualTo(1L);
    }

    private String create(final String title) {

        final Map<String,
            Object> created = client.post()
                .uri(PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of(TITLE, title))
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).as("a created dossier answers its representation").isNotNull();

        return String.valueOf(created.get(ID));
    }

    private long count(final String prefix) {

        final String body = client.get()
            .uri(PATH + "/count?titleStartsWith=" + prefix)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        assertThat(body).as("the count answers a number").isNotNull();

        return Long.parseLong(body.trim());
    }

    private List<Map<String, Object>> trash() {

        return client.get()
            .uri(TRASH_PATH)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBodyList(JSON_OBJECT)
            .returnResult()
            .getResponseBody();
    }

    private List<String> trashIds() {

        return trash().stream().map(entry -> String.valueOf(entry.get(ID))).toList();
    }

    private Map<String, Object> trashEntry(final String id) {

        return trash().stream()
            .filter(entry -> id.equals(String.valueOf(entry.get(ID))))
            .findFirst()
            .orElseThrow(() -> new AssertionError("the trash does not hold " + id));
    }

    // Each case names its dossiers with a prefix of its own, so a count or a title never sees another case's rows.
    private static String unique() {

        return "dossier-" + UUID.randomUUID();
    }
}
