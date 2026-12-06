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
 * Proves a GraphQL mutation is validated like the REST create it stands for.
 *
 * <p>
 * The generated input class carries no constraint, so the mutation checks the
 * model it builds: a create leaving out the required {@code reference} is
 * refused with {@code BAD_REQUEST}, naming the field, before the store is
 * reached — the store's own refusal of the same row would name no field.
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
class OrderGraphQlValidationFT {

    /** The error type a refused input is reported as. */
    private static final String BAD_REQUEST = "BAD_REQUEST";

    /** The message naming the field a blank or missing reference refuses. */
    private static final String BLANK_REFERENCE = "reference: must not be blank";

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

        final WebTestClient client = WebTestClient.bindToServer()
            .baseUrl("http://localhost:" + port + "/graphql")
            .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.mintForRole("USER"))
            .build();
        tester = HttpGraphQlTester.create(client);
    }

    @Test
    void shouldRefuseCreateMissingRequiredFieldNamingIt() {

        tester.document("mutation { createOrder(input: {}) { id } }")
            .execute()
            .errors()
            .expect(error -> BAD_REQUEST.equals(String.valueOf(error.getErrorType()))
                && error.getMessage() != null
                && error.getMessage().contains(BLANK_REFERENCE))
            .verify();

        final Integer stored = tester.document("{ orders(first: 10) { edges { node { id } } } }")
            .execute()
            .path("orders.edges")
            .entityList(Object.class)
            .get()
            .size();
        assertThat(stored).as("nothing was written").isZero();
    }

    @Test
    void shouldRefuseCreateWithBlankReferenceNamingIt() {

        tester.document("mutation { createOrder(input: {reference: \" \"}) { id } }")
            .execute()
            .errors()
            .expect(error -> BAD_REQUEST.equals(String.valueOf(error.getErrorType()))
                && error.getMessage() != null
                && error.getMessage().contains(BLANK_REFERENCE))
            .verify();
    }
}
