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

package dev.daymor.ultimanexus.jvm.example.spring.crud.persistencejdbc;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves over HTTP that a mooring keeps its to-one reference to a dock on the Spring Data JDBC store: created by the
 * dock's id, read back with the dock, re-pointed and cleared by JSON patches (a merge patch on the reference is refused
 * by the framework), and refused when the id
 * names no dock.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(PostgresContainerTestConfig.class)
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
class MooringDockReferenceFT {

    /** The docks collection. */
    private static final String DOCKS = "/api/docks";

    /** The moorings collection. */
    private static final String MOORINGS = "/api/moorings";

    /** The JSON patch media type. */
    private static final MediaType JSON_PATCH = MediaType.parseMediaType("application/json-patch+json");

    /** The merge patch media type. */
    private static final MediaType MERGE_PATCH = MediaType.parseMediaType("application/merge-patch+json");

    /** The JSON path of the referenced dock's id. */
    private static final String DOCK_ID_PATH = "$.dock.id";

    /** Types a JSON object body. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {

        };

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldReadBackTheDockTheMooringWasCreatedWith() {

        final String dock = create(DOCKS, "{\"name\":\"pier-1\"}");
        final String mooring = create(MOORINGS, mooringBody("m-1", dock));

        client.get()
            .uri(MOORINGS + '/' + mooring)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(DOCK_ID_PATH)
            .isEqualTo(dock)
            .jsonPath("$.name")
            .isEqualTo("m-1");

        delete(MOORINGS, mooring);
        delete(DOCKS, dock);
    }

    @Test
    void shouldRepointClearAndDeleteTheReferenceThroughPatches() {

        final String first = create(DOCKS, "{\"name\":\"pier-2\"}");
        final String second = create(DOCKS, "{\"name\":\"pier-3\"}");
        final String mooring = create(MOORINGS, mooringBody("m-2", first));

        client.patch()
            .uri(MOORINGS + '/' + mooring)
            .contentType(JSON_PATCH)
            .body(repoint(second))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(DOCK_ID_PATH)
            .isEqualTo(second);
        assertDockOf(mooring, second);

        client.patch()
            .uri(MOORINGS + '/' + mooring)
            .contentType(MERGE_PATCH)
            .body("{\"dock\":{\"id\":\"" + first + "\"}}")
            .exchange()
            .expectStatus()
            .isBadRequest();
        assertDockOf(mooring, second);

        client.patch()
            .uri(MOORINGS + '/' + mooring)
            .contentType(JSON_PATCH)
            .body(repoint(first))
            .exchange()
            .expectStatus()
            .isOk();
        assertDockOf(mooring, first);

        client.patch()
            .uri(MOORINGS + '/' + mooring)
            .contentType(JSON_PATCH)
            .body("[{\"op\":\"remove\",\"path\":\"/dock\"}]")
            .exchange()
            .expectStatus()
            .isOk();
        client.get()
            .uri(MOORINGS + '/' + mooring)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(DOCK_ID_PATH)
            .doesNotExist();

        delete(MOORINGS, mooring);
        delete(DOCKS, first);
        delete(DOCKS, second);
    }

    @Test
    void shouldRefuseMooringNamingNoDock() {

        client.post()
            .uri(MOORINGS)
            .contentType(MediaType.APPLICATION_JSON)
            .body(mooringBody("m-3", "00000000-0000-0000-0000-000000000042"))
            .exchange()
            .expectStatus()
            .is4xxClientError();
    }

    private void assertDockOf(final String mooring, final String dock) {

        client.get()
            .uri(MOORINGS + '/' + mooring)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(DOCK_ID_PATH)
            .isEqualTo(dock);
    }

    private String create(final String collection, final String body) {

        final Map<String,
            Object> created = client.post()
                .uri(collection)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).isNotNull();
        return String.valueOf(created.get("id"));
    }

    private void delete(final String collection, final String id) {

        client.delete().uri(collection + '/' + id).exchange().expectStatus().isNoContent();
    }

    private static String repoint(final String dock) {

        return "[{\"op\":\"replace\",\"path\":\"/dock\",\"value\":{\"id\":\"%s\"}}]".formatted(dock);
    }

    private static String mooringBody(final String name, final String dock) {

        return "{\"name\":\"%s\",\"dock\":{\"id\":\"%s\"}}".formatted(name, dock);
    }
}
