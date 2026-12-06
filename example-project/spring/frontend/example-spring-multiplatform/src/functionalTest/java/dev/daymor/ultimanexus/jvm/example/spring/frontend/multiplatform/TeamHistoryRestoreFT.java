/*
 * Copyright (C) 2026 daymor.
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

import java.util.Map;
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
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves a team is restored to a recorded revision in an application that rejects unknown request properties, which is
 * the framework's default.
 *
 * <p>
 * The restore starts from the team as the caller reads it, which carries the identifier its request type has no place
 * for. Under the strict reading of request bodies that identifier must not turn the restore into a
 * {@code 400 Bad Request}.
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
class TeamHistoryRestoreFT {

    /** The roles that may read and write. */
    private static final String[] AGENT_ROLES = {
        "REPORTER", "AGENT"
    };

    /** The teams endpoint. */
    private static final String TEAMS = "/api/teams";

    /** The key of a team's name. */
    private static final String NAME = "name";

    /** The key of a team's identifier. */
    private static final String ID = "id";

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
    void shouldPutTheRecordedNameBackWhenTheApplicationRejectsUnknownRequestProperties() {

        final String original = "team-" + UUID.randomUUID();
        final String path = TEAMS + "/" + create(original);
        agent().put()
            .uri(path)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of(NAME, original + "-renamed"))
            .exchange()
            .expectStatus()
            .isOk();

        final Map<String,
            Object> restored = agent().post()
                .uri(path + "/history/1/restore")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(restored).containsEntry(NAME, original);
    }

    private String create(final String name) {

        final Map<String,
            Object> created = agent().post()
                .uri(TEAMS)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(NAME, name))
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).isNotNull();
        return String.valueOf(created.get(ID));
    }

    private RestTestClient agent() {

        return client.mutate()
            .defaultHeader("Authorization", "Bearer " + jwtTestFactory.mintForRoles(AGENT_ROLES))
            .build();
    }
}
