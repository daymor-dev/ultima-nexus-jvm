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
import java.util.Map;
import java.util.stream.IntStream;

import jakarta.persistence.EntityManagerFactory;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.jspecify.annotations.Nullable;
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
 * End-to-end functional test for the batched relationship fields.
 *
 * <p>
 * The generated resolvers carry {@code @BatchMapping}, so a page of
 * parents resolves its relationship in one query rather than one per
 * row. Only a running engine can show that the emitted schema actually
 * binds to those resolvers — a generator assertion cannot.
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
class BatchedRelationshipFT {

    /** The name of the customer created by the tests. */
    private static final String CUSTOMER_NAME = "Batched Customer";

    /** The number of orders linked to one customer, high enough that per-row loading would stand out. */
    private static final int ORDER_COUNT = 10;

    /** The paged read of orders selecting each order's owning customer. */
    private static final String ORDERS_WITH_CUSTOMER = "{ orders(first: 50) { edges { node { customer { name } } } } }";

    /** The mutation-payload variable name. */
    private static final String INPUT = "input";

    /** The order's business-reference field. */
    private static final String REFERENCE = "reference";

    /** The port the application bound to. */
    @LocalServerPort
    private int port;

    /** The factory the Hibernate statistics counting the batched query are read from. */
    @Autowired
    private EntityManagerFactory entityManagerFactory;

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
    void shouldNotScaleQueriesWithThePageSizeWhenFieldIsBatched() {

        final String customerId = createCustomer();
        final List<String> orderIds = createOrders(customerId);
        final Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        tester.document(ORDERS_WITH_CUSTOMER).execute();

        final long queries = statistics.getPrepareStatementCount();

        // A statistics counter that is switched off reads zero, which would pass the ceiling below without
        // measuring anything.
        assertThat(queries).as("hibernate statistics must be enabled for this test to mean anything").isPositive();

        // The whole point of @BatchMapping: resolving the field across the page must not cost a query per
        // row. Asserting a ceiling rather than an exact count keeps this from breaking on an unrelated
        // change to how the page itself is read.
        assertThat(queries).isLessThan(ORDER_COUNT);
        orderIds.forEach(this::deleteOrder);
        deleteCustomer(customerId);
    }

    @Test
    void shouldResolveTheOwningCustomerWhenOrdersArePaged() {

        final String customerId = createCustomer();
        final List<String> orderIds = createOrders(customerId);

        final List<String> names = tester.document(ORDERS_WITH_CUSTOMER)
            .execute()
            .path("orders.edges[*].node.customer.name")
            .entityList(String.class)
            .get();

        assertThat(names).contains(CUSTOMER_NAME);
        orderIds.forEach(this::deleteOrder);
        deleteCustomer(customerId);
    }

    @Test
    void shouldResolveEveryOrderOfTheCustomerWhenCustomersArePaged() {

        final String customerId = createCustomer();
        final List<String> orderIds = createOrders(customerId);

        final List<String> references
            = tester.document("{ customers(first: 50) { edges { node { name orders { reference } } } } }")
                .execute()
                .path("customers.edges[*].node.orders[*].reference")
                .entityList(String.class)
                .get();

        assertThat(references).hasSize(ORDER_COUNT);
        orderIds.forEach(this::deleteOrder);
        deleteCustomer(customerId);
    }

    @Test
    void shouldAnswerNullWhenTheOrderReferencesNoCustomer() {

        final String orderId = createOrder(null, "ORD-ORPHAN");

        // A parent whose relationship matched nothing must render as null rather than failing the query, so
        // one missing row never costs the client the rest of its response.
        tester.document("query($id: ID!) { order(id: $id) { customer { name } } }")
            .variable("id", orderId)
            .execute()
            .path("order.customer")
            .valueIsNull();

        deleteOrder(orderId);
    }

    @Test
    void shouldAnswerEmptyListWhenTheCustomerHasNoOrder() {

        final String customerId = createCustomer();

        final List<String> orders = tester.document("query($id: ID!) { customer(id: $id) { orders { reference } } }")
            .variable("id", customerId)
            .execute()
            .path("customer.orders")
            .entityList(String.class)
            .get();

        assertThat(orders).isEmpty();
        deleteCustomer(customerId);
    }

    private String createCustomer() {

        return tester.document("mutation($input: CustomerInput!) { createCustomer(input: $input) { id } }")
            .variable(INPUT, Map.of("name", CUSTOMER_NAME))
            .execute()
            .path("createCustomer.id")
            .entity(String.class)
            .get();
    }

    private List<String> createOrders(final String customerId) {

        return IntStream.range(0, ORDER_COUNT).mapToObj(index -> createOrder(customerId, "ORD-" + index)).toList();
    }

    private String createOrder(final @Nullable String customerId, final String reference) {

        // The link travels as its own identifier argument rather than a field of the payload: a GraphQL
        // input type cannot reference an output type, so a nested customer object is not expressible.
        return tester
            .document("mutation($input: OrderInput!, $customerId: ID) "
                + "{ createOrder(input: $input, customerId: $customerId) { id } }")
            .variable(INPUT, Map.of(REFERENCE, reference))
            .variable("customerId", customerId)
            .execute()
            .path("createOrder.id")
            .entity(String.class)
            .get();
    }

    private void deleteOrder(final String id) {

        tester.document("mutation($id: ID!) { deleteOrder(id: $id) }").variable("id", id).execute();
    }

    private void deleteCustomer(final String id) {

        tester.document("mutation($id: ID!) { deleteCustomer(id: $id) }").variable("id", id).execute();
    }
}
