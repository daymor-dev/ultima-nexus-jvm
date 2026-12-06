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

package dev.daymor.ultimanexus.jvm.example.spring.crud.ownedby;

import java.util.Map;
import java.util.UUID;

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
 * The contract of an owned entity that points at another owned entity, written
 * once; the stores whose bodies can name the reference add the writes over HTTP.
 *
 * <p>
 * A pin is its caller's own, and the row it points at belongs to somebody else.
 * The reference is stored as an identifier, so a body could name any row at all:
 * it is checked against the rows the caller may read, never taken at its word,
 * on a create, a replacement and a patch alike. A refusal is a {@code 404}, the
 * answer an absent row gives, and nothing is stored or changed. The owner of the
 * pin itself cannot be injected through a body either.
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
abstract class AbstractReferenceScopeOwnership {

    /** The first caller's subject. */
    static final String ALICE = "reference-alice";

    /** The second caller's subject. */
    static final String BOB = "reference-bob";

    /** The identifier property of a created row. */
    private static final String ID = "id";

    /** The role both callers hold, so only ownership can separate them. */
    private static final String USER = "USER";

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** The bearer-token scheme prefix. */
    private static final String BEARER = "Bearer ";

    /** How many characters of a random UUID make a note unique to one test run. */
    private static final int UNIQUE_LENGTH = 8;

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

    /**
     * Returns the pins' collection endpoint.
     *
     * @return the collection path, such as {@code /api/reminder-pins}.
     */
    abstract String pins();

    /**
     * Returns the endpoint of the rows the pins point at.
     *
     * @return the collection path, such as {@code /api/reminders}.
     */
    abstract String targets();

    /**
     * Returns the name of the pin's reference property.
     *
     * @return the property, such as {@code reminder}.
     */
    abstract String property();

    /**
     * Returns the JSON body of a pin.
     *
     * @param  note   the pin's note.
     * @param  target the row it points at.
     * @return        the request body.
     */
    String pinBody(final String note, final String target) {

        return "{\"note\":\"%s\",\"%s\":{\"id\":\"%s\"}}".formatted(note, property(), target);
    }

    /**
     * Returns the JSON body replacing a pin, which names the row it replaces.
     *
     * @param  id     the pin being replaced.
     * @param  note   the pin's new note.
     * @param  target the row it points at.
     * @return        the request body.
     */
    String replacement(final String id, final String note, final String target) {

        return "{\"id\":\"%s\",\"note\":\"%s\",\"%s\":{\"id\":\"%s\"}}".formatted(id, note, property(), target);
    }

    String createTargetAs(final String subject, final boolean published) {

        return create(subject, targets(), "{\"title\":\"%s\",\"published\":%s}".formatted(unique("Target"), published));
    }

    String createPinAs(final String subject, final String note, final String target) {

        return create(subject, pins(), pinBody(note, target));
    }

    String create(final String subject, final String collection, final String body) {

        final Map<String,
            Object> created = clientFor(subject).post()
                .uri(collection)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).as("a created row answers its own representation").isNotNull();

        return String.valueOf(created.get(ID));
    }

    String referenceOf(final String subject, final String pin) {

        final Map<String,
            Object> fetched = clientFor(subject).get()
                .uri(pins() + '/' + pin)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(fetched).as("a fetched pin answers its own representation").isNotNull();
        assertThat(fetched.get(property())).as("the pin's reference").isInstanceOf(Map.class);

        return String.valueOf(((Map<?, ?>) fetched.get(property())).get(ID));
    }

    long countOf(final String subject, final String note) {

        final String body = clientFor(subject).get()
            .uri(pins() + "/count?noteStartsWith=" + note)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        assertThat(body).as("a count answers a number").isNotNull();

        return Long.parseLong(body.trim());
    }

    RestTestClient clientFor(final String subject) {

        return client.mutate()
            .defaultHeader(AUTHORIZATION, BEARER + jwtTestFactory.mintForSubject(subject, USER))
            .build();
    }

    static String unique(final String stem) {

        return stem + UUID.randomUUID().toString().substring(0, UNIQUE_LENGTH);
    }
}
