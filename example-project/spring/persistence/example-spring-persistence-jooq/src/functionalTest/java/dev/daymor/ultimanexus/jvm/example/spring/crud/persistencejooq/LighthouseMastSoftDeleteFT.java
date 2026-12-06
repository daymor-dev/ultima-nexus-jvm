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

import java.util.Map;
import java.util.UUID;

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
 * End-to-end functional test that a soft-deleted mast leaves a lighthouse's masts, against a real PostgreSQL through
 * the generated MVC controllers and jOOQ adapters.
 *
 * <p>
 * The link between a lighthouse and a mast lives in a join table, so deleting a mast does not unlink it. The cases
 * decide what a reader sees meanwhile: the linked page, its count and the lighthouse read back all leave the deleted
 * mast out, exactly as the mast's own listing does, and restoring the mast puts it back.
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
class LighthouseMastSoftDeleteFT {

    /** The masts collection. */
    private static final String MASTS = "/api/masts";

    /** The lighthouses collection. */
    private static final String LIGHTHOUSES = "/api/lighthouses";

    /** The identifier property of the response body. */
    private static final String ID = "id";

    /** The path segment addressing one resource by id. */
    private static final String BY_ID = "/{id}";

    /** The path template of a lighthouse addressed by id. */
    private static final String LIGHTHOUSE_PATH = LIGHTHOUSES + BY_ID;

    /** The path template of a lighthouse's masts. */
    private static final String LINKED = LIGHTHOUSE_PATH + "/masts";

    /** The path template of one link between a lighthouse and a mast. */
    private static final String LINK_PATH = LINKED + "/{mastId}";

    /** The path template of a mast addressed by id. */
    private static final String MAST_PATH = MASTS + BY_ID;

    /** The path template of the restore of a mast addressed by id. */
    private static final String RESTORE = MAST_PATH + "/restore";

    /** The body type of a JSON object. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {

        };

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldLeaveDeletedMastOutOfTheLinkedPageTheCountAndTheLighthouseWhenDeleted() {

        final String lighthouse = create(LIGHTHOUSES, "north-" + UUID.randomUUID());
        final String kept = create(MASTS, "kept-" + UUID.randomUUID());
        final String deleted = create(MASTS, "deleted-" + UUID.randomUUID());
        link(lighthouse, kept);
        link(lighthouse, deleted);
        assertThat(linkedPage(lighthouse)).as("both masts are linked").contains(kept, deleted);
        assertThat(linkedCount(lighthouse)).isEqualTo(2L);

        client.delete().uri(MAST_PATH, deleted).exchange().expectStatus().isNoContent();

        assertThat(linkedPage(lighthouse)).as("the linked page leaves the deleted mast out")
            .contains(kept)
            .doesNotContain(deleted);
        assertThat(linkedCount(lighthouse)).as("the count leaves it out too").isEqualTo(1L);
        assertThat(lighthouse(lighthouse)).as("the lighthouse read back carries only the visible mast")
            .contains(kept)
            .doesNotContain(deleted);
    }

    @Test
    void shouldShowRestoredMastAmongTheLighthouseMastsAgain() {

        final String lighthouse = create(LIGHTHOUSES, "south-" + UUID.randomUUID());
        final String mast = create(MASTS, "restored-" + UUID.randomUUID());
        link(lighthouse, mast);
        client.delete().uri(MAST_PATH, mast).exchange().expectStatus().isNoContent();
        assertThat(linkedPage(lighthouse)).doesNotContain(mast);

        client.post().uri(RESTORE, mast).exchange().expectStatus().isNoContent();

        assertThat(linkedPage(lighthouse)).as("the link survived the delete and shows again").contains(mast);
        assertThat(linkedCount(lighthouse)).isEqualTo(1L);
        assertThat(lighthouse(lighthouse)).contains(mast);
    }

    private String create(final String collection, final String name) {

        final Map<String,
            Object> created = client.post()
                .uri(collection)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"name\":\"" + name + "\"}")
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).as("a created resource answers its representation").isNotNull();

        return String.valueOf(created.get(ID));
    }

    private void link(final String lighthouse, final String mast) {

        client.put().uri(LINK_PATH, lighthouse, mast).exchange().expectStatus().is2xxSuccessful();
    }

    private String linkedPage(final String lighthouse) {

        return body(client.get().uri(LINKED, lighthouse));
    }

    private String lighthouse(final String lighthouse) {

        return body(client.get().uri(LIGHTHOUSE_PATH, lighthouse));
    }

    private long linkedCount(final String lighthouse) {

        return Long.parseLong(body(client.get().uri(LINKED + "/count", lighthouse)).trim());
    }

    private static String body(final RestTestClient.RequestHeadersSpec<?> request) {

        final String body
            = request.exchange().expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody();

        assertThat(body).as("the read answers a body").isNotNull();

        return body;
    }
}
