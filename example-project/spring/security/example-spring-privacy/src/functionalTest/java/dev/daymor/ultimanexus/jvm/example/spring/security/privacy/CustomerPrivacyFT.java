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
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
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
 * End-to-end functional test for the generated {@code @PersonalData}
 * access and erasure endpoints.
 *
 * <p>
 * Creates a customer and an order belonging to them, then exercises both
 * rights over HTTP: the export must reach the order's personal field
 * through the relationship rather than only the subject's own row, and the
 * erasure must clear personal data across the whole graph while leaving
 * the commercial fields the business still needs.
 * </p>
 *
 * <p>
 * Every test cleans up the rows it created. The context is shared across
 * the class, so a row left behind would shift a later test's counts.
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
// The filter chain is on, as it is in a deployed application: the privacy routes are authorised by who calls them,
// so this test calls as an administrator, who may act for any customer. Who else may is CustomerPrivacyAccessFT's.
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=true")
@ActiveProfiles("test")
class CustomerPrivacyFT {

    /** The base path the {@code Customer} entity is exposed at. */
    private static final String CUSTOMERS = "/api/customers";

    /** The base path a privacy request is answered at. */
    private static final String PRIVACY = "/api/privacy/subjects/";

    /** The identifier field, in request bodies and responses. */
    private static final String ID_FIELD = "id";

    /** The customer's name field. */
    private static final String NAME_FIELD = "name";

    /** The customer's email field. */
    private static final String EMAIL_FIELD = "email";

    /** The customer's phone field. */
    private static final String PHONE_FIELD = "phone";

    /** The order's reference field — not personal data. */
    private static final String REFERENCE_FIELD = "reference";

    /** The name the created customer carries. */
    private static final String NAME = "Ada Lovelace";

    /** The email the created customer carries. */
    private static final String EMAIL = "ada@example.com";

    /** The phone the created customer carries. */
    private static final String PHONE = "+44 20 7946 0000";

    /** The address the created order carries. */
    private static final String ADDRESS = "12 Rue de la Paix";

    /** The reference the created order carries. */
    private static final String REFERENCE = "ORD-4471";

    /** The total the created order carries. */
    private static final String TOTAL = "89.90";

    /** The replacement an anonymizing erasure writes over the name. */
    private static final String REDACTED_NAME = "REDACTED";

    /** The replacement an anonymizing erasure writes over the email. */
    private static final String REDACTED_EMAIL = "redacted@example.invalid";

    /** The entity-type field naming which entity an exported record came from. */
    private static final String ENTITY_TYPE_FIELD = "entityType";

    /** The data-subject entity's name, as an exported record reports it. */
    private static final String CUSTOMER_TYPE = "Customer";

    /** The number of entities a full export spans — the subject and its order. */
    private static final int GRAPH_SIZE = 2;

    /** The response shape every privacy and CRUD read is decoded into. */
    private static final ParameterizedTypeReference<Map<String, Object>> MAP_BODY
        = new ParameterizedTypeReference<>() {};

    /** The administrator role the privacy routes admit besides the subject. */
    private static final String ADMIN_ROLE = "ADMIN";

    /** The HTTP test client bound to the running server. */
    @Autowired
    private RestTestClient client;

    /** Mints the bearer token the administrator calls with. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** Reads back the customer an order is linked to. */
    @Autowired
    private CustomerRepository customerRepository;

    /** Seeds the order carrying the subject's personal data. */
    @Autowired
    private OrderRepository orderRepository;

    @Test
    void shouldReachEveryEntityHoldingPersonalDataWhenSubjectIsExported() {

        // Arrange
        final String customerId = createCustomer();
        final String orderId = createOrder(customerId);

        try {

            // Act
            final List<Map<String, Object>> records = exportOf(customerId);

            // Assert
            assertThat(records).hasSize(GRAPH_SIZE)
                .extracting(record -> record.get(ENTITY_TYPE_FIELD))
                .containsExactlyInAnyOrder(CUSTOMER_TYPE, "Order");
        } finally {

            deleteOrder(orderId);
            deleteCustomer(customerId);
        }
    }

    @Test
    void shouldReportTheSubjectsOwnValuesWhenExported() {

        // Arrange
        final String customerId = createCustomer();

        try {

            // Act
            final Map<String, Object> subjectRecord = recordOf(exportOf(customerId), CUSTOMER_TYPE);

            // Assert
            assertThat(valuesOf(subjectRecord)).containsEntry(NAME_FIELD, NAME)
                .containsEntry(EMAIL_FIELD, EMAIL)
                .containsEntry(PHONE_FIELD, PHONE);
        } finally {

            deleteCustomer(customerId);
        }
    }

    @Test
    void shouldWriteDeclaredReplacementsWhenSubjectIsAnonymized() {

        // Arrange
        final String customerId = createCustomer();

        try {

            // Act
            eraseSubject(customerId);

            // Assert
            final Map<String, Object> customer = readCustomer(customerId);
            assertThat(customer).containsEntry(NAME_FIELD, REDACTED_NAME).containsEntry(EMAIL_FIELD, REDACTED_EMAIL);
            assertThat(customer.get(PHONE_FIELD)).isNull();
        } finally {

            deleteCustomer(customerId);
        }
    }

    @Test
    void shouldClearPersonalDataThroughTheRelationshipWhenSubjectIsErased() {

        // Arrange
        final String customerId = createCustomer();
        final String orderId = createOrder(customerId);

        try {

            // Act
            eraseSubject(customerId);

            // Assert
            assertThat(readOrder(orderId).getDeliveryAddress()).isNull();
        } finally {

            deleteOrder(orderId);
            deleteCustomer(customerId);
        }
    }

    @Test
    void shouldKeepCommercialFieldsWhenSubjectIsErased() {

        // Arrange
        final String customerId = createCustomer();
        final String orderId = createOrder(customerId);

        try {

            // Act
            eraseSubject(customerId);

            // Assert
            final OrderEntity order = readOrder(orderId);
            assertThat(order.getReference()).isEqualTo(REFERENCE);
            assertThat(order.getTotal()).isEqualByComparingTo(TOTAL);
        } finally {

            deleteOrder(orderId);
            deleteCustomer(customerId);
        }
    }

    @Test
    void shouldAnswerAnEmptyExportWhenSubjectIsUnknown() {

        // Act
        final List<Map<String, Object>> records = exportOf("00000000-0000-0000-0000-000000000000");

        // Assert
        assertThat(records).isEmpty();
    }

    @Test
    void shouldReportWhatWasErasedWhenErasureCompletes() {

        // Arrange
        final String customerId = createCustomer();

        try {

            // Act
            final Map<String, Object> report = eraseSubject(customerId);

            // Assert
            assertThat(report).containsKey("erasedAt").containsKey("erased");
        } finally {

            deleteCustomer(customerId);
        }
    }

    private RestTestClient admin() {

        return client.mutate()
            .defaultHeader("Authorization", "Bearer " + jwtTestFactory.mintForSubject("privacy-admin", ADMIN_ROLE))
            .build();
    }

    private String createCustomer() {

        final Map<?,
            ?> created = admin().post()
                .uri(CUSTOMERS)
                .body(Map.of(NAME_FIELD, NAME, EMAIL_FIELD, EMAIL, PHONE_FIELD, PHONE))
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(Map.class)
                .returnResult()
                .getResponseBody();
        assertThat(created).isNotNull();
        return String.valueOf(created.get(ID_FIELD));
    }

    /**
     * Seeds an order linked to the customer, through the repository rather
     * than the REST surface.
     *
     * <p>
     * The link is what this test is about, and a relationship is the one
     * thing a create request cannot establish on its own — the generated
     * write DTO carries the related entity, not a bare identifier. Saving
     * the association directly keeps the test focused on the privacy
     * behaviour rather than on how a relationship is posted.
     * </p>
     *
     * @param  customerId the customer the order belongs to.
     * @return            the created order's identifier.
     */
    private String createOrder(final String customerId) {

        final CustomerEntity customer = customerRepository.findById(UUID.fromString(customerId)).orElseThrow();
        final OrderEntity order = OrderEntity.builder()
            .reference(REFERENCE)
            .total(new BigDecimal(TOTAL))
            .deliveryAddress(ADDRESS)
            .customer(customer)
            .build();
        return String.valueOf(orderRepository.save(order).getId());
    }

    private List<Map<String, Object>> exportOf(final String customerId) {

        final Map<String,
            Object> export = admin().get()
                .uri(PRIVACY + customerId + "/export")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(MAP_BODY)
                .returnResult()
                .getResponseBody();
        assertThat(export).isNotNull();
        return recordsOf(export);
    }

    private Map<String, Object> eraseSubject(final String customerId) {

        final Map<String,
            Object> report = admin().post()
                .uri(PRIVACY + customerId + "/erase")
                .body(Map.of("strategy", "ANONYMIZE"))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(MAP_BODY)
                .returnResult()
                .getResponseBody();
        assertThat(report).isNotNull();
        return report;
    }

    private Map<String, Object> readCustomer(final String customerId) {

        final Map<String,
            Object> found = admin().get()
                .uri(CUSTOMERS + "/" + customerId)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(MAP_BODY)
                .returnResult()
                .getResponseBody();
        assertThat(found).isNotNull();
        return found;
    }

    /**
     * Reads the order back from the store.
     *
     * <p>
     * Read through the repository rather than {@code GET /orders/{id}}
     * because the order's reference to the customer is lazy and the
     * framework runs with {@code open-in-view} disabled — mapping the
     * relationship for a response needs a session the read no longer has.
     * That is the framework's own behaviour and not what this test is
     * about; the assertions below concern only the order's own columns.
     * </p>
     *
     * @param  orderId the order's identifier.
     * @return         the persisted order.
     */
    private OrderEntity readOrder(final String orderId) {

        return orderRepository.findById(UUID.fromString(orderId)).orElseThrow();
    }

    private void deleteCustomer(final String customerId) {

        admin().delete().uri(CUSTOMERS + "/" + customerId).exchange();
    }

    private void deleteOrder(final String orderId) {

        orderRepository.deleteById(UUID.fromString(orderId));
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> recordsOf(final Map<String, Object> export) {

        return (List<Map<String, Object>>) export.get("records");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> valuesOf(final Map<String, Object> record) {

        return (Map<String, Object>) record.get("values");
    }

    private static Map<String, Object> recordOf(final List<Map<String, Object>> records, final String entityType) {

        return records.stream()
            .filter(record -> entityType.equals(record.get(ENTITY_TYPE_FIELD)))
            .findFirst()
            .orElseThrow(() -> new AssertionError("No exported record for entity type " + entityType));
    }
}
