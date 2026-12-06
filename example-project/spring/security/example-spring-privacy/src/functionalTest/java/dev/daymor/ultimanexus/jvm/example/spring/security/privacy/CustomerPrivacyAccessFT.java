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

package dev.daymor.ultimanexus.jvm.example.spring.security.privacy;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.example.spring.security.privacy.persistence.CustomerEntity;
import dev.daymor.ultimanexus.jvm.example.spring.security.privacy.persistence.CustomerRepository;
import dev.daymor.ultimanexus.jvm.example.spring.security.privacy.persistence.OrderEntity;
import dev.daymor.ultimanexus.jvm.example.spring.security.privacy.persistence.OrderRepository;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves who may export and erase a data subject through the generated privacy routes.
 *
 * <p>
 * The routes act on a person's whole data, so reaching them is not the same as being allowed to: a caller who is
 * signed in but is neither the subject nor an administrator must be refused, and a caller who is not signed in must be
 * told to sign in. Each refusal is paired with an assertion that the data is untouched afterwards, because a route that
 * answered {@code 403} after erasing would pass a status-only check. The subject themself and an administrator are
 * admitted, so a policy that refused everyone fails here too.
 * </p>
 *
 * <p>
 * The same class holds the application's say in an erasure. A guard that refuses leaves every row untouched, and
 * follow-up work that fails rolls the erasure back, because both run inside the erasure's transaction.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
@AutoConfigureRestTestClient
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=true")
@ActiveProfiles("test")
class CustomerPrivacyAccessFT {

    /** The base path the {@code Customer} entity is exposed at. */
    private static final String CUSTOMERS = "/api/customers";

    /** The base path a privacy request is answered at. */
    private static final String PRIVACY = "/api/privacy/subjects/";

    /** The export route's trailing segment. */
    private static final String EXPORT = "/export";

    /** The erase route's trailing segment. */
    private static final String ERASE = "/erase";

    /** The body of an anonymizing erasure request. */
    private static final Map<String, String> ANONYMIZE = Map.of("strategy", "ANONYMIZE");

    /** The role the privacy routes admit besides the subject. */
    private static final String ADMIN = "ADMIN";

    /** The subject of the administrator the tests call as. */
    private static final String ADMIN_SUBJECT = "privacy-admin";

    /** The role an ordinary signed-in user holds. */
    private static final String USER = "USER";

    /** The HTTP {@code Authorization} header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** The bearer-token scheme prefix. */
    private static final String BEARER = "Bearer ";

    /** The name the seeded customer carries. */
    private static final String NAME = "Ada Lovelace";

    /** The email the seeded customer carries. */
    private static final String EMAIL = "ada@example.com";

    /** The address the seeded order carries. */
    private static final String ADDRESS = "12 Rue de la Paix";

    /** The name an anonymizing erasure writes over the customer's name. */
    private static final String REDACTED_NAME = "REDACTED";

    /** The HTTP test client bound to the running server. */
    @Autowired
    private RestTestClient client;

    /** Mints a bearer token for any subject and roles. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** Seeds and reads back the customers. */
    @Autowired
    private CustomerRepository customerRepository;

    /** Seeds and reads back the orders. */
    @Autowired
    private OrderRepository orderRepository;

    /** The application's erasure guard and hook, which the tests drive. */
    @Autowired
    private ErasureJournal journal;

    @Test
    void shouldRefuseTheExportOfAnotherSubjectWhenTheCallerIsSignedInButNotAdmitted() {

        final UUID customer = seedCustomer();

        try {

            as(UUID.randomUUID().toString(), USER).get()
                .uri(PRIVACY + customer + EXPORT)
                .exchange()
                .expectStatus()
                .isForbidden();
        } finally {

            customerRepository.deleteById(customer);
        }
    }

    @Test
    void shouldNotDiscloseTheSubjectsDataInTheRefusalOfAnExport() {

        final UUID customer = seedCustomer();

        try {

            final String body = as(UUID.randomUUID().toString(), USER).get()
                .uri(PRIVACY + customer + EXPORT)
                .exchange()
                .expectBody(String.class)
                .returnResult()
                .getResponseBody();

            assertThat(body).doesNotContain(EMAIL).doesNotContain(NAME);
        } finally {

            customerRepository.deleteById(customer);
        }
    }

    @Test
    void shouldRefuseAndNotEraseAnotherSubjectWhenTheCallerIsSignedInButNotAdmitted() {

        final UUID customer = seedCustomer();
        final UUID order = seedOrder(customer);

        try {

            as(UUID.randomUUID().toString(), USER).post()
                .uri(PRIVACY + customer + ERASE)
                .body(ANONYMIZE)
                .exchange()
                .expectStatus()
                .isForbidden();

            assertThat(customerRepository.findById(customer)).get().extracting(CustomerEntity::getName).isEqualTo(NAME);
            assertThat(orderRepository.findById(order)).get()
                .extracting(OrderEntity::getDeliveryAddress)
                .isEqualTo(ADDRESS);
        } finally {

            orderRepository.deleteById(order);
            customerRepository.deleteById(customer);
        }
    }

    // The role is matched exactly: a caller whose role merely resembles the admitted one is a stranger.
    @Test
    void shouldRefuseCallerWhoseRoleOnlyResemblesTheAdmittedOne() {

        final UUID customer = seedCustomer();

        try {

            as(UUID.randomUUID().toString(), "admin").get()
                .uri(PRIVACY + customer + EXPORT)
                .exchange()
                .expectStatus()
                .isForbidden();
        } finally {

            customerRepository.deleteById(customer);
        }
    }

    @Test
    void shouldAnswerUnauthorizedToAnExportWhenNobodyIsSignedIn() {

        final UUID customer = seedCustomer();

        try {

            client.get().uri(PRIVACY + customer + EXPORT).exchange().expectStatus().isUnauthorized();
        } finally {

            customerRepository.deleteById(customer);
        }
    }

    @Test
    void shouldAnswerUnauthorizedAndNotEraseWhenNobodyIsSignedIn() {

        final UUID customer = seedCustomer();

        try {

            client.post().uri(PRIVACY + customer + ERASE).body(ANONYMIZE).exchange().expectStatus().isUnauthorized();

            assertThat(customerRepository.findById(customer)).get().extracting(CustomerEntity::getName).isEqualTo(NAME);
        } finally {

            customerRepository.deleteById(customer);
        }
    }

    @Test
    void shouldExportTheirOwnDataWhenTheCallerIsTheSubject() {

        final UUID customer = seedCustomer();

        try {

            final String body = as(customer.toString(), USER).get()
                .uri(PRIVACY + customer + EXPORT)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(String.class)
                .returnResult()
                .getResponseBody();

            assertThat(body).contains(EMAIL);
        } finally {

            customerRepository.deleteById(customer);
        }
    }

    @Test
    void shouldEraseTheirOwnDataWhenTheCallerIsTheSubject() {

        final UUID customer = seedCustomer();

        try {

            as(customer.toString(), USER).post()
                .uri(PRIVACY + customer + ERASE)
                .body(ANONYMIZE)
                .exchange()
                .expectStatus()
                .isOk();

            assertThat(customerRepository.findById(customer)).get()
                .extracting(CustomerEntity::getName)
                .isEqualTo(REDACTED_NAME);
        } finally {

            customerRepository.deleteById(customer);
        }
    }

    @Test
    void shouldExportAnotherSubjectsDataWhenTheCallerIsAnAdministrator() {

        final UUID customer = seedCustomer();

        try {

            final String body = as(ADMIN_SUBJECT, ADMIN).get()
                .uri(PRIVACY + customer + EXPORT)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(String.class)
                .returnResult()
                .getResponseBody();

            assertThat(body).contains(EMAIL);
        } finally {

            customerRepository.deleteById(customer);
        }
    }

    @Test
    void shouldEraseAnotherSubjectWhenTheCallerIsAnAdministrator() {

        final UUID customer = seedCustomer();

        try {

            as(ADMIN_SUBJECT, ADMIN).post()
                .uri(PRIVACY + customer + ERASE)
                .body(ANONYMIZE)
                .exchange()
                .expectStatus()
                .isOk();

            assertThat(customerRepository.findById(customer)).get()
                .extracting(CustomerEntity::getName)
                .isEqualTo(REDACTED_NAME);
        } finally {

            customerRepository.deleteById(customer);
        }
    }

    @Test
    void shouldRefuseTheErasureAndChangeNothingWhenTheApplicationsGuardObjects() {

        final UUID customer = seedCustomer();
        final UUID order = seedOrder(customer);
        journal.refuse(customer.toString());

        try {

            as(ADMIN_SUBJECT, ADMIN).post()
                .uri(PRIVACY + customer + ERASE)
                .body(ANONYMIZE)
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);

            assertThat(customerRepository.findById(customer)).get().extracting(CustomerEntity::getName).isEqualTo(NAME);
            assertThat(orderRepository.findById(order)).get()
                .extracting(OrderEntity::getDeliveryAddress)
                .isEqualTo(ADDRESS);
        } finally {

            journal.forget(customer.toString());
            orderRepository.deleteById(order);
            customerRepository.deleteById(customer);
        }
    }

    @Test
    void shouldRollTheWholeErasureBackWhenTheApplicationsFollowUpFails() {

        final UUID customer = seedCustomer();
        final UUID order = seedOrder(customer);
        journal.failFollowUp(customer.toString());

        try {

            as(ADMIN_SUBJECT, ADMIN).post()
                .uri(PRIVACY + customer + ERASE)
                .body(ANONYMIZE)
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);

            assertThat(customerRepository.findById(customer)).get().extracting(CustomerEntity::getName).isEqualTo(NAME);
            assertThat(orderRepository.findById(order)).get()
                .extracting(OrderEntity::getDeliveryAddress)
                .isEqualTo(ADDRESS);
        } finally {

            journal.forget(customer.toString());
            orderRepository.deleteById(order);
            customerRepository.deleteById(customer);
        }
    }

    @Test
    void shouldRunTheApplicationsFollowUpInsideTheErasureTransaction() {

        final UUID customer = seedCustomer();

        try {

            as(ADMIN_SUBJECT, ADMIN).post()
                .uri(PRIVACY + customer + ERASE)
                .body(ANONYMIZE)
                .exchange()
                .expectStatus()
                .isOk();

            assertThat(journal.followedUpInTransaction(customer.toString())).isTrue();
        } finally {

            journal.forget(customer.toString());
            customerRepository.deleteById(customer);
        }
    }

    private RestTestClient as(final String subject, final String role) {

        return client.mutate()
            .defaultHeader(AUTHORIZATION, BEARER + jwtTestFactory.mintForSubject(subject, role))
            .build();
    }

    private UUID seedCustomer() {

        return customerRepository.save(CustomerEntity.builder().name(NAME).email(EMAIL).build()).getId();
    }

    private UUID seedOrder(final UUID customerId) {

        final CustomerEntity customer = customerRepository.findById(customerId).orElseThrow();
        return orderRepository.save(OrderEntity.builder()
            .reference("ORD-1")
            .total(new BigDecimal("10.00"))
            .deliveryAddress(ADDRESS)
            .customer(customer)
            .build()).getId();
    }
}
