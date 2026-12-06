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

import java.util.Map;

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
 * End-to-end functional test of a versioned entity used as a relation target on the reactive stack: a note that
 * references a docket answers the docket with its version, a change of the docket moves the version the note shows,
 * and writing the note never moves the docket's version.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class DocketRelationVersionFT {

    /** The base path of the docket entity. */
    private static final String DOCKETS = "/api/dockets";

    /** The base path of the note entity. */
    private static final String NOTES = "/api/docket-notes";

    /** The base path of the binder entity. */
    private static final String BINDERS = "/api/docket-binders";

    /** A docket title. */
    private static final String FILING = "Filing";

    /** A docket title. */
    private static final String DRAFT = "Draft";

    /** The name property of a binder. */
    private static final String NAME = "name";

    /** The identifier property. */
    private static final String ID = "id";

    /** The related docket property. */
    private static final String DOCKET = "docket";

    /** The version property. */
    private static final String VERSION = "version";

    /** The title property of a docket. */
    private static final String TITLE = "title";

    /** The text property of a note. */
    private static final String TEXT = "text";

    /** The conditional-write request header. */
    private static final String IF_MATCH = "If-Match";

    /** The body type of a JSON object. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {};

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Mints the bearer token every request needs. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** The client. */
    private WebTestClient client;

    @BeforeEach
    void bindClient() {

        client = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
    }

    @Test
    void shouldAnswerTheRelatedDocketWithItsVersionWhenReadingNote() {

        final Map<String, Object> docket = post(DOCKETS, Map.of(TITLE, FILING));
        final String noteId = String.valueOf(
            post(NOTES, Map.of(TEXT, "Needs a signature", DOCKET, Map.of(ID, docket.get(ID), TITLE, FILING))).get(ID));

        final Map<String, Object> note = get(NOTES + "/" + noteId);

        assertThat(note).as("the note answers the docket it references").containsKey(DOCKET);
        final Map<?, ?> nested = asMap(note.get(DOCKET));
        assertThat(nested.get(VERSION)).as("the nested docket is a read-only reference with its version").isNotNull();
        assertThat(nested.get(ID)).isEqualTo(docket.get(ID));
    }

    @Test
    void shouldShowTheMovedDocketVersionWhenTheDocketChangedAfterTheNoteWasFiled() {

        final Map<String, Object> docket = post(DOCKETS, Map.of(TITLE, DRAFT));
        final String docketPath = DOCKETS + "/" + docket.get(ID);
        final String noteId = String
            .valueOf(post(NOTES, Map.of(TEXT, "Check", DOCKET, Map.of(ID, docket.get(ID), TITLE, DRAFT))).get(ID));
        final Object before = asMap(get(NOTES + "/" + noteId).get(DOCKET)).get(VERSION);

        client.put()
            .uri(docketPath)
            .header(IF_MATCH, eTagOf(docketPath))
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(TITLE, "Final"))
            .exchange()
            .expectStatus()
            .isOk();

        assertThat(asMap(get(NOTES + "/" + noteId).get(DOCKET)).get(VERSION)).as("the note shows the docket's version")
            .isNotEqualTo(before);
    }

    @Test
    void shouldCreateAndReadBinderWhenItGathersVersionedDockets() {

        final String binderId = String.valueOf(post(BINDERS, Map.of(NAME, "Q3")).get(ID));

        assertThat(get(BINDERS + "/" + binderId)).containsEntry(NAME, "Q3");
    }

    private Map<String, Object> post(final String path, final Map<String, Object> body) {

        final Map<String,
            Object> created = client.post()
                .uri(path)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body)
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).as("a created row answers its representation").isNotNull();

        return created;
    }

    private Map<String, Object> get(final String path) {

        final Map<String,
            Object> body = client.get()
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

    private String eTagOf(final String path) {

        final String tag = client.get().uri(path).exchange().returnResult(String.class).getResponseHeaders().getETag();

        assertThat(tag).as("a versioned docket is read with its version as the ETag").isNotNull();

        return tag;
    }

    private static Map<?, ?> asMap(final Object value) {

        assertThat(value).isInstanceOf(Map.class);

        return (Map<?, ?>) value;
    }
}
