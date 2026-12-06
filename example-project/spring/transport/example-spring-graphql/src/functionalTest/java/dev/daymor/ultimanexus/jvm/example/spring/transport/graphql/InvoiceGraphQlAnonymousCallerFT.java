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

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.graphql.ResponseError;
import org.springframework.graphql.test.tester.HttpGraphQlTester;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

/**
 * End-to-end functional test proving that a {@code @Secured} entity's
 * GraphQL fields are guarded where they are resolved, not only by the
 * security chain in front of the endpoint.
 *
 * <p>
 * The application here opens every route no rule names, so an anonymous
 * request reaches the GraphQL engine. The invoice fields still refuse it:
 * the query and the mutation each answer with an {@code UNAUTHORIZED} error
 * and no data, which is what a client needs to tell "sign in" apart from
 * "you may not".
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.permit-unmatched-exchanges=true")
@ActiveProfiles("test")
class InvoiceGraphQlAnonymousCallerFT {

    /** The port the application bound to. */
    @LocalServerPort
    private int port;

    @Test
    void shouldReportUnauthorizedWhenAnonymousCallerQueries() {

        anonymous().document("{ invoices(first: 10) { edges { node { number } } } }")
            .execute()
            .errors()
            .expect(InvoiceGraphQlAnonymousCallerFT::isUnauthorized)
            .verify()
            .path("invoices")
            .pathDoesNotExist();
    }

    @Test
    void shouldReportUnauthorizedWhenAnonymousCallerMutates() {

        anonymous().document("mutation { createInvoice(input: {number: \"INV-ANON\"}) { id } }")
            .execute()
            .errors()
            .expect(InvoiceGraphQlAnonymousCallerFT::isUnauthorized)
            .verify()
            .path("createInvoice")
            .pathDoesNotExist();
    }

    private static boolean isUnauthorized(final ResponseError error) {

        return "UNAUTHORIZED".equals(String.valueOf(error.getErrorType()));
    }

    private HttpGraphQlTester anonymous() {

        return HttpGraphQlTester
            .create(WebTestClient.bindToServer().baseUrl("http://localhost:" + port + "/graphql").build());
    }
}
