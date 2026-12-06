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
import java.util.function.Predicate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.graphql.ResponseError;
import org.springframework.graphql.test.tester.HttpGraphQlTester;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves {@code @Secured} holds over GraphQL on the reactive stack, as it does
 * on the blocking one.
 *
 * <p>
 * The reactive resolver returns a publisher from every query and mutation,
 * which is what a reactive application's method security needs to evaluate a
 * role guard at all. Each case drives the real {@code /graphql} endpoint with a
 * different credential; the admitted calls are asserted beside each refusal,
 * because a surface refusing everyone would pass every negative case alone.
 * </p>
 *
 * <p>
 * Shares {@link VoucherStoreRefusalFT}'s configuration, so the suites run on one
 * application context.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class LedgerGraphQlSecurityFT {

    /** The role that writes ledgers. */
    private static final String ADMIN = "ADMIN";

    /** The role that reads ledgers. */
    private static final String USER = "USER";

    /** The ledger name the tests write. */
    private static final String NAME = "Operating";

    /** The identifier variable name. */
    private static final String ID = "id";

    /** The mutation opening a ledger. */
    private static final String CREATE
        = "mutation { createLedger(input: {name: \"" + NAME + "\", entries: 3}) { id } }";

    /** The single-ledger query. */
    private static final String BY_ID = "query($id: ID!) { ledger(id: $id) { name } }";

    /** The paged ledger query. */
    private static final String LIST = "{ ledgers(first: 10) { edges { node { name } } } }";

    /** The mutation closing a ledger. */
    private static final String DELETE = "mutation($id: ID!) { deleteLedger(id: $id) }";

    /** The port the application bound to. */
    @LocalServerPort
    private int port;

    /** Mints the callers' bearer tokens. */
    @Autowired
    private JwtTestFactory tokens;

    @Test
    void shouldRefuseRequestWithoutTokenBeforeTheEngineRuns() {

        client().build()
            .post()
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of("query", LIST))
            .exchange()
            .expectStatus()
            .isUnauthorized();
    }

    @Test
    void shouldReportForbiddenWhenCallerHoldsNoLedgerRole() {

        caller("COURIER").document(LIST)
            .execute()
            .errors()
            .expect(forbidden())
            .verify()
            .path("ledgers")
            .pathDoesNotExist();
    }

    @Test
    void shouldReportForbiddenWhenReaderTriesToOpenLedger() {

        caller(USER).document(CREATE)
            .execute()
            .errors()
            .expect(forbidden())
            .verify()
            .path("createLedger")
            .pathDoesNotExist();
    }

    @Test
    void shouldLetReaderReadAndListWhatWriterOpened() {

        final String id = createAsAdmin();

        try {

            final String name = caller(USER).document(BY_ID)
                .variable(ID, id)
                .execute()
                .path("ledger.name")
                .entity(String.class)
                .get();

            assertThat(name).isEqualTo(NAME);
            caller(USER).document(LIST)
                .execute()
                .path("ledgers.edges[*].node.name")
                .entityList(String.class)
                .contains(NAME);
        } finally {

            deleteAsAdmin(id);
        }
    }

    @Test
    void shouldReportForbiddenWhenReaderTriesToCloseLedger() {

        final String id = createAsAdmin();

        try {

            caller(USER).document(DELETE).variable(ID, id).execute().errors().expect(forbidden()).verify();
        } finally {

            deleteAsAdmin(id);
        }
    }

    private String createAsAdmin() {

        return caller(ADMIN).document(CREATE).execute().path("createLedger.id").entity(String.class).get();
    }

    private void deleteAsAdmin(final String id) {

        caller(ADMIN).document(DELETE).variable(ID, id).executeAndVerify();
    }

    private HttpGraphQlTester caller(final String role) {

        return HttpGraphQlTester
            .create(client().defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.mintForRole(role)).build());
    }

    private WebTestClient.Builder client() {

        return WebTestClient.bindToServer().baseUrl("http://localhost:" + port + "/graphql");
    }

    private static Predicate<ResponseError> forbidden() {

        return error -> "FORBIDDEN".equals(String.valueOf(error.getErrorType()));
    }
}
