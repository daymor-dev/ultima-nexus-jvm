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

package dev.daymor.ultimanexus.jvm.example.spring.transport.graphql;

import java.util.Map;
import java.util.function.Predicate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.graphql.ResponseError;
import org.springframework.graphql.test.tester.HttpGraphQlTester;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test proving that {@code @Secured} holds over
 * GraphQL exactly as it does over REST.
 *
 * <p>
 * Each case drives the real {@code /graphql} endpoint with a different
 * credential: none, a token for a role no invoice field admits, a token for
 * the reading role, and a token for the writing role. A request without a
 * token is refused by the security chain before the GraphQL engine runs, as
 * a REST request would be; an authenticated caller lacking a field's role
 * gets a {@code FORBIDDEN} error and no data for that field. Asserting the
 * admitted calls alongside each refusal matters: a surface that refused
 * everyone would pass every negative case on its own.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
@ActiveProfiles("test")
class InvoiceGraphQlSecurityFT {

    /** The role that reads and writes invoices. */
    private static final String CLERK = "CLERK";

    /** The role that only reads invoices. */
    private static final String AUDITOR = "AUDITOR";

    /** The invoice number the tests issue. */
    private static final String NUMBER = "INV-1";

    /** The identifier variable name. */
    private static final String ID = "id";

    /** The mutation issuing an invoice. */
    private static final String CREATE = "mutation { createInvoice(input: {number: \"" + NUMBER + "\"}) { id } }";

    /** The single-invoice query. */
    private static final String BY_ID = "query($id: ID!) { invoice(id: $id) { number } }";

    /** The paged invoice query. */
    private static final String LIST = "{ invoices(first: 10) { edges { node { number } } } }";

    /** The mutation cancelling an invoice. */
    private static final String DELETE = "mutation($id: ID!) { deleteInvoice(id: $id) }";

    /** The port the application bound to. */
    @LocalServerPort
    private int port;

    /** Mints the callers' bearer tokens. */
    @Autowired
    private JwtTestFactory tokens;

    @Test
    void shouldRefuseRequestWithoutTokenBeforeTheEngineRuns() {

        // The chain is deny-by-default, so an anonymous request never reaches a resolver, exactly as a REST request
        // without a token is refused.
        client().build()
            .post()
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of("query", LIST))
            .exchange()
            .expectStatus()
            .isUnauthorized();
    }

    @Test
    void shouldReportForbiddenWhenCallerHoldsNoInvoiceRole() {

        caller("USER").document(LIST)
            .execute()
            .errors()
            .expect(forbidden())
            .verify()
            .path("invoices")
            .pathDoesNotExist();
    }

    @Test
    void shouldReportForbiddenWhenReaderTriesToIssueAnInvoice() {

        caller(AUDITOR).document(CREATE)
            .execute()
            .errors()
            .expect(forbidden())
            .verify()
            .path("createInvoice")
            .pathDoesNotExist();
    }

    @Test
    void shouldLetReaderReadWhatWriterIssued() {

        final String id = createAsClerk();

        try {

            final String number = caller(AUDITOR).document(BY_ID)
                .variable(ID, id)
                .execute()
                .path("invoice.number")
                .entity(String.class)
                .get();

            assertThat(number).isEqualTo(NUMBER);
        } finally {

            deleteAsClerk(id);
        }
    }

    @Test
    void shouldLetReaderListWhatWriterIssued() {

        final String id = createAsClerk();

        try {

            caller(AUDITOR).document(LIST)
                .execute()
                .path("invoices.edges[*].node.number")
                .entityList(String.class)
                .contains(NUMBER);
        } finally {

            deleteAsClerk(id);
        }
    }

    @Test
    void shouldReportForbiddenWhenReaderTriesToCancelAnInvoice() {

        final String id = createAsClerk();

        try {

            // Invoice names no delete role, so deletes fall back to the write roles — as they do over REST and gRPC.
            caller(AUDITOR).document(DELETE).variable(ID, id).execute().errors().expect(forbidden()).verify();
        } finally {

            deleteAsClerk(id);
        }
    }

    private String createAsClerk() {

        return caller(CLERK).document(CREATE).execute().path("createInvoice.id").entity(String.class).get();
    }

    private void deleteAsClerk(final String id) {

        caller(CLERK).document(DELETE).variable(ID, id).executeAndVerify();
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
