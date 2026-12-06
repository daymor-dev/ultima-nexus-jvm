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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the server half of the offline sync contract over HTTP against the running application.
 *
 * <p>
 * The generated offline repository records the version a queued update or delete was based on and pushes it as
 * {@code If-Match}. Two devices that edit one ticket offline therefore reach the server one after the other with the
 * same version, and the second must be refused with {@code 412 Precondition Failed} instead of silently replacing the
 * first. These cases pin that behaviour on the generated endpoints, so the client's conflict outcome rests on a
 * server that really refuses.
 * </p>
 *
 * <p>
 * Nothing here asks the server to honour a client-chosen identity: a row created offline is queued under a local
 * identity and the client maps it to the one the server assigns (see the multiplatform frontend guide), so the create
 * endpoint is unchanged.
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
class TicketConditionalWriteFT {

    /** The generated JSON collection endpoint of the tickets. */
    private static final String TICKETS_API = "/api/tickets";

    /** The roles that may read and write tickets. */
    private static final String[] AGENT_ROLES = {
        "REPORTER", "AGENT"
    };

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** The HTTP {@code If-Match} header name. */
    private static final String IF_MATCH = "If-Match";

    /** The bearer-token scheme prefix. */
    private static final String BEARER = "Bearer ";

    /** The key an answered row carries its identifier under. */
    private static final String ID = "id";

    /** The key a row carries its version under. */
    private static final String VERSION = "version";

    /** The key the ticket's title is sent under. */
    private static final String TITLE = "title";

    /** The title a ticket is created with. */
    private static final String FIRST = "first";

    /** The title the first device gives the ticket. */
    private static final String RENAMED_ON_A = "renamed on device A";

    /** The title another device gives the ticket meanwhile. */
    private static final String EDITED_ELSEWHERE = "edited elsewhere";

    /** The HTTP status of a refused precondition. */
    private static final int PRECONDITION_FAILED = 412;

    /** The separator between a collection path and a row's identifier. */
    private static final String ROW_SEPARATOR = "/";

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
    void shouldRefuseUpdatesBasedOnVersionsAnotherDeviceAlreadyReplaced() {

        final RestTestClient agent = agent();
        final String path = TICKETS_API + ROW_SEPARATOR + create(agent, FIRST);
        final String seen = eTagOf(agent, path);

        update(agent, path, seen, RENAMED_ON_A).expectStatus().isOk();

        update(agent, path, seen, "renamed on device B").expectStatus().isEqualTo(PRECONDITION_FAILED);
        assertThat(titleOf(agent, path)).as("the first device's edit survives the second's stale one")
            .isEqualTo(RENAMED_ON_A);
    }

    @Test
    void shouldAcceptAnUpdateBasedOnTheCurrentVersionAndAdvanceIt() {

        final RestTestClient agent = agent();
        final String path = TICKETS_API + ROW_SEPARATOR + create(agent, FIRST);
        final String before = eTagOf(agent, path);

        update(agent, path, before, "second").expectStatus().isOk();

        assertThat(eTagOf(agent, path)).as("every accepted write bumps the version").isNotEqualTo(before);
    }

    @Test
    void shouldRefuseDeletesBasedOnStaleVersionsAndKeepTheRow() {

        final RestTestClient agent = agent();
        final String path = TICKETS_API + ROW_SEPARATOR + create(agent, FIRST);
        final String seen = eTagOf(agent, path);
        update(agent, path, seen, EDITED_ELSEWHERE).expectStatus().isOk();

        agent.delete().uri(path).header(IF_MATCH, seen).exchange().expectStatus().isEqualTo(PRECONDITION_FAILED);

        assertThat(titleOf(agent, path)).as("the delete that lost must not have removed the row")
            .isEqualTo(EDITED_ELSEWHERE);
        agent.delete().uri(path).header(IF_MATCH, eTagOf(agent, path)).exchange().expectStatus().is2xxSuccessful();
    }

    @Test
    void shouldPublishTheVersionInDetailAndListBodiesMatchingTheEntityTag() {

        final RestTestClient agent = agent();
        final String id = create(agent, FIRST);
        final String path = TICKETS_API + ROW_SEPARATOR + id;

        final Map<String, Object> detail = bodyOf(agent, path);
        final List<Map<String, Object>> page = contentOf(bodyOf(agent, TICKETS_API + "?size=500"));
        final Map<String, Object> listed
            = page.stream().filter(row -> id.equals(String.valueOf(row.get(ID)))).findFirst().orElseThrow();

        assertThat(detail).as("a pull stores this with the row").containsKey(VERSION);
        assertThat(quoted(detail.get(VERSION))).as("the same source of truth as the ETag header")
            .isEqualTo(eTagOf(agent, path));
        assertThat(listed.get(VERSION)).as("list rows carry it too").isEqualTo(detail.get(VERSION));
    }

    @Test
    void shouldRefuseStaleWritesBasedOnTheVersionReadFromTheBody() {

        final RestTestClient agent = agent();
        final String path = TICKETS_API + ROW_SEPARATOR + create(agent, FIRST);
        final String seen = quoted(bodyOf(agent, path).get(VERSION));

        update(agent, path, seen, RENAMED_ON_A).expectStatus().isOk();

        update(agent, path, seen, EDITED_ELSEWHERE).expectStatus().isEqualTo(PRECONDITION_FAILED);
        agent.delete().uri(path).header(IF_MATCH, seen).exchange().expectStatus().isEqualTo(PRECONDITION_FAILED);
        assertThat(bodyOf(agent, path).get(VERSION)).as("the winner's version is published").isNotNull();
    }

    private static String quoted(final Object version) {

        return "\"" + version + '"';
    }

    private static Map<String, Object> bodyOf(final RestTestClient caller, final String path) {

        final Map<String,
            Object> body = caller.get()
                .uri(path)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(body).isNotNull();

        return body;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> contentOf(final Map<String, Object> page) {

        return (List<Map<String, Object>>) page.getOrDefault("content", List.of());
    }

    private static RestTestClient.ResponseSpec update(
        final RestTestClient caller, final String path, final String version, final String title) {

        return caller.put()
            .uri(path)
            .header(IF_MATCH, version)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of(TITLE, title))
            .exchange();
    }

    private static String create(final RestTestClient caller, final String title) {

        final Map<String,
            Object> created = caller.post()
                .uri(TICKETS_API)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(TITLE, title))
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).as("a created ticket answers its own representation").isNotNull();

        return String.valueOf(created.get(ID));
    }

    private static String eTagOf(final RestTestClient caller, final String path) {

        final HttpHeaders headers = caller.get()
            .uri(path)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(JSON_OBJECT)
            .returnResult()
            .getResponseHeaders();

        assertThat(headers.getETag()).as("a versioned ticket is read with its version as the ETag").isNotNull();

        return headers.getETag();
    }

    private static String titleOf(final RestTestClient caller, final String path) {

        final Map<String,
            Object> row = caller.get()
                .uri(path)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(row).isNotNull();

        return String.valueOf(row.get(TITLE));
    }

    private RestTestClient agent() {

        return client.mutate().defaultHeader(AUTHORIZATION, BEARER + jwtTestFactory.mintForRoles(AGENT_ROLES)).build();
    }
}
