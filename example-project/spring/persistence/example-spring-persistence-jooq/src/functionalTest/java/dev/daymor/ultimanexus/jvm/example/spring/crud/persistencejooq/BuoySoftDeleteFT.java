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

package dev.daymor.ultimanexus.jvm.example.spring.crud.persistencejooq;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test of the soft delete and restore of a jOOQ entity, against a real PostgreSQL
 * through the generated MVC controller, service and jOOQ adapter.
 *
 * <p>
 * The cases decide what a soft delete promises: the row is hidden from every read (by id, the filtered count) but
 * kept in the table, listed in the trash and restorable; deleting or restoring what is not in the matching state is
 * {@code 404}; and a write to a hidden row neither reaches it nor brings it back.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(PostgresContainerTestConfig.class)
@TestPropertySource(properties = {
    "ultima-nexus.security.filter-chain.enabled=false", "vaadin.productionMode=true"
})
class BuoySoftDeleteFT {

    /** The base path the {@code Buoy} entity is exposed at. */
    private static final String PATH = "/api/buoys";

    /** The trash listing. */
    private static final String TRASH_PATH = PATH + "/deleted";

    /** The path template of a buoy addressed by id. */
    private static final String BY_ID = PATH + "/{id}";

    /** The path template of the restore of a buoy addressed by id. */
    private static final String RESTORE = BY_ID + "/restore";

    /** The suffix naming the buoy a restore keeps. */
    private static final String KEEP = "-keep";

    /** The suffix naming the buoy a refused write must not change. */
    private static final String ORIGINAL = "-original";

    /** The name property of the request and response bodies. */
    private static final String NAME = "name";

    /** The identifier property of the response body. */
    private static final String ID = "id";

    /** The body type of a JSON object. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {

        };

    /** The body type of a JSON array of objects. */
    private static final ParameterizedTypeReference<List<Map<String, Object>>> JSON_OBJECTS
        = new ParameterizedTypeReference<>() {

        };

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldHideBuoyFromReadsButKeepTheRowWhenDeleted() {

        final String prefix = unique();
        final String id = create(prefix + "-a");
        create(prefix + "-b");
        assertThat(count(prefix)).as("both buoys are counted").isEqualTo(2L);

        client.delete().uri(BY_ID, id).exchange().expectStatus().isNoContent();

        client.get().uri(BY_ID, id).exchange().expectStatus().isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(count(prefix)).as("the hidden buoy is no longer counted").isEqualTo(1L);
        assertThat(trashEntry(id)).as("the row is flagged, not removed").containsEntry(NAME, prefix + "-a");
    }

    @Test
    void shouldListDeletedBuoyInTheTrashAndNotTheLiveOnes() {

        final String prefix = unique();
        final String deleted = create(prefix + "-deleted");
        final String live = create(prefix + "-live");

        client.delete().uri(BY_ID, deleted).exchange().expectStatus().isNoContent();

        assertThat(trashIds()).as("the trash lists the deleted buoy only").contains(deleted).doesNotContain(live);
    }

    @Test
    void shouldShowBuoyAgainWhenRestored() {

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
            .jsonPath("$." + NAME)
            .isEqualTo(prefix + KEEP);
        assertThat(count(prefix)).as("the restored buoy is counted again").isEqualTo(1L);
        assertThat(trashIds()).as("the trash no longer holds it").doesNotContain(id);
    }

    @Test
    void shouldAnswerNotFoundWhenDeletingBuoyAlreadyDeleted() {

        final String id = create(unique());
        client.delete().uri(BY_ID, id).exchange().expectStatus().isNoContent();

        client.delete().uri(BY_ID, id).exchange().expectStatus().isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void shouldAnswerNotFoundWhenRestoringBuoyThatIsNotDeletedOrUnknown() {

        final String live = create(unique());

        client.post().uri(RESTORE, live).exchange().expectStatus().isEqualTo(HttpStatus.NOT_FOUND);
        client.post().uri(RESTORE, UUID.randomUUID()).exchange().expectStatus().isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void shouldNotReachOrResurrectBuoyWhenWrittenWhileDeleted() {

        final String prefix = unique();
        final String id = create(prefix + ORIGINAL);
        client.delete().uri(BY_ID, id).exchange().expectStatus().isNoContent();

        client.put()
            .uri(BY_ID, id)
            .contentType(MediaType.APPLICATION_JSON)
            .body(nameBody(prefix + "-rewritten"))
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.NOT_FOUND);

        client.get().uri(BY_ID, id).exchange().expectStatus().isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(trashEntry(id)).as("the hidden row is untouched by the refused write")
            .containsEntry(NAME, prefix + ORIGINAL);
    }

    private String create(final String name) {

        final Map<String,
            Object> created = client.post()
                .uri(PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(nameBody(name))
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).as("a created buoy answers its representation").isNotNull();

        return String.valueOf(created.get(ID));
    }

    private long count(final String prefix) {

        final String body = client.get()
            .uri(PATH + "/count?nameStartsWith=" + prefix)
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
            .expectBody(JSON_OBJECTS)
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

    private static String nameBody(final String name) {

        return "{\"name\":\"" + name + "\"}";
    }

    // Each case names its buoys with a prefix of its own, so a count or a name never sees another case's rows.
    private static String unique() {

        return "buoy-" + UUID.randomUUID();
    }
}
