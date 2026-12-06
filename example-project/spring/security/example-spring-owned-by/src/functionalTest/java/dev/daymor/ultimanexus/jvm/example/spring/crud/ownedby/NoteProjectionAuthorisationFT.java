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
 * Proves that the three projection reads of a role-restricted entity are gated by its read roles: the named
 * projection page, the named projection by id and the ad-hoc {@code ?fields=} projection.
 *
 * <p>
 * None of the generated projection endpoints carries a method-level authorisation; the gate is the URL rule the
 * entity's security contribution registers. Each endpoint is asked by an anonymous caller, who must be told to
 * authenticate, by an authenticated caller who holds no read role, who must be refused, and by a caller who holds the
 * role, who must be served, so a rule that gates nothing and a rule that gates everything both fail.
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
class NoteProjectionAuthorisationFT {

    /** The generated collection endpoint for the role-restricted entity. */
    private static final String NOTES = "/api/notes";

    /** The named projection's collection endpoint. */
    private static final String SUMMARIES = NOTES + "/summaries";

    /** The named projection's lookup-by-id segment. */
    private static final String SUMMARY_SEGMENT = "/summary";

    /** The ad-hoc field projection's query, appended to the collection and to a lookup by id. */
    private static final String FIELDS_QUERY = "?fields=text";

    /** The ad-hoc field projection of the collection. */
    private static final String FIELDS = NOTES + FIELDS_QUERY;

    /** The role the entity's read matrix admits. */
    private static final String USER = "USER";

    /** A role the entity's read matrix does not admit. */
    private static final String GUEST = "GUEST";

    /** The subject every caller of this suite presents. */
    private static final String SUBJECT = "projection-authorisation";

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** The bearer-token scheme prefix. */
    private static final String BEARER = "Bearer ";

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
    void shouldAskAnonymousCallerToAuthenticateOnEveryProjectionRead() {

        final String id = createAsUser();

        for (final String uri: projectionUris(id)) {

            client.get().uri(uri).exchange().expectStatus().isUnauthorized();
        }
    }

    @Test
    void shouldRefuseCallerWithoutTheReadRoleOnEveryProjectionRead() {

        final String id = createAsUser();
        final RestTestClient guest = clientFor(GUEST);

        for (final String uri: projectionUris(id)) {

            guest.get().uri(uri).exchange().expectStatus().isForbidden();
        }
    }

    @Test
    void shouldServeCallerWithTheReadRoleOnEveryProjectionRead() {

        final String id = createAsUser();
        final RestTestClient user = clientFor(USER);

        for (final String uri: projectionUris(id)) {

            user.get().uri(uri).exchange().expectStatus().isOk();
        }
    }

    private static String[] projectionUris(final String id) {

        return new String[] {
            SUMMARIES, NOTES + "/" + id + SUMMARY_SEGMENT, FIELDS, NOTES + "/" + id + FIELDS_QUERY
        };
    }

    private String createAsUser() {

        final Map<String,
            Object> created = clientFor(USER).post()
                .uri(NOTES)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"text\":\"" + OwnershipFtHttp.unique("authorisation") + "\"}")
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).as("a created row answers its own representation").isNotNull();

        return String.valueOf(created.get("id"));
    }

    private RestTestClient clientFor(final String role) {

        return client.mutate()
            .defaultHeader(AUTHORIZATION, BEARER + jwtTestFactory.mintForSubject(SUBJECT, role))
            .build();
    }
}
