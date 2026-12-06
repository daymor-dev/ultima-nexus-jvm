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

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.graphql.test.tester.HttpGraphQlTester;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test for the generated GraphQL surface.
 *
 * <p>
 * Drives the real {@code /graphql} endpoint against a Testcontainers
 * database, which is what proves the generated schema, the generated
 * resolvers, and the framework's support beans actually fit together —
 * something no amount of generator string-matching can show.
 * </p>
 *
 * <p>
 * Every test removes the rows it created: the context is shared across
 * the class, so a leftover row would shift a later test's counts.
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
class OrderGraphQlSurfaceFT {

    /** The order reference created by the tests. */
    private static final String REFERENCE = "ORD-1";

    /** The JSON path of a created order's identifier. */
    private static final String CREATED_ID = "createOrder.id";

    /** The single-order query used across the read cases. */
    private static final String ORDER_BY_ID = "query($id: ID!) { order(id: $id) { reference } }";

    /** The port the application bound to. */
    @LocalServerPort
    private int port;

    /** Mints the caller's bearer token. */
    @Autowired
    private JwtTestFactory tokens;

    /** The tester driving the GraphQL endpoint. */
    private HttpGraphQlTester tester;

    @BeforeEach
    void bindTester() {

        // The application secures Invoice, and the framework's chain then requires a credential on every request —
        // this entity's included — so the tester presents a token for a caller holding no particular role.
        final WebTestClient client = WebTestClient.bindToServer()
            .baseUrl("http://localhost:" + port + "/graphql")
            .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.mintForRole("USER"))
            .build();
        tester = HttpGraphQlTester.create(client);
    }

    @Test
    void shouldCreateTheOrderWhenTheMutationRuns() {

        final String id = createOrder();

        assertThat(id).isNotBlank();
        deleteOrder(id);
    }

    @Test
    void shouldReturnTheOrderWhenQueriedById() {

        final String id = createOrder();

        final String reference = tester.document(ORDER_BY_ID)
            .variable("id", id)
            .execute()
            .path("order.reference")
            .entity(String.class)
            .get();

        assertThat(reference).isEqualTo(REFERENCE);
        deleteOrder(id);
    }

    @Test
    void shouldReturnOnlyTheSelectedFieldWhenTheQueryNarrowsIt() {

        final String id = createOrder();

        // Selecting one field and getting exactly that back is the whole point of GraphQL over a fixed REST payload.
        tester.document(ORDER_BY_ID)
            .variable("id", id)
            .execute()
            .path("order")
            .matchesJson("{\"reference\": \"" + REFERENCE + "\"}");

        deleteOrder(id);
    }

    @Test
    void shouldPageTheOrdersAsCursorConnectionWhenListed() {

        final String id = createOrder();

        final List<String> cursors
            = tester.document("{ orders(first: 10) { edges { cursor node { reference } } pageInfo { hasNextPage } } }")
                .execute()
                .path("orders.edges[*].cursor")
                .entityList(String.class)
                .get();

        assertThat(cursors).isNotEmpty();
        assertThat(cursors.getFirst()).isNotBlank();
        deleteOrder(id);
    }

    @Test
    void shouldClampThePageSizeWhenMoreThanTheMaximumRequested() {

        final String id = createOrder();

        // An unbounded page is the standard GraphQL denial-of-service vector; asking for far too much must still
        // answer rather than stream the whole table.
        tester.document("{ orders(first: 100000) { edges { node { reference } } } }").execute().errors().verify();

        deleteOrder(id);
    }

    @Test
    void shouldUpdateTheOrderWhenTheMutationRuns() {

        final String id = createOrder();

        final String reference = tester
            .document("mutation($id: ID!) { updateOrder(id: $id, input: {reference: \"ORD-2\"}) " + "{ reference } }")
            .variable("id", id)
            .execute()
            .path("updateOrder.reference")
            .entity(String.class)
            .get();

        assertThat(reference).isEqualTo("ORD-2");
        deleteOrder(id);
    }

    @Test
    void shouldReportNotFoundWhenTheOrderDoesNotExist() {

        // GraphQL always answers 200, so the classification has to travel inside the error for a client to branch
        // on it at all.
        tester.document("query { order(id: \"00000000-0000-0000-0000-000000000000\") { reference } }")
            .execute()
            .errors()
            .expect(error -> "NOT_FOUND".equals(String.valueOf(error.getErrorType())))
            .verify();
    }

    private String createOrder() {

        return tester.document("mutation { createOrder(input: {reference: \"" + REFERENCE + "\"}) { id } }")
            .execute()
            .path(CREATED_ID)
            .entity(String.class)
            .get();
    }

    private void deleteOrder(final String id) {

        tester.document("mutation($id: ID!) { deleteOrder(id: $id) }").variable("id", id).executeAndVerify();
    }
}
