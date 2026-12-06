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
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves that a table holding the data subject's identifier as a plain value joins the subject's graph.
 *
 * <p>
 * {@code RefreshToken} has no relationship to {@code Customer}: its column {@code customerId} is marked
 * {@code @SubjectId}, and that alone must bring its rows into both rights. The second erasure test pairs the
 * positive case with its negative — another customer's token is left alone — so a lookup that matched every row
 * fails.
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
class SubjectKeyPrivacyFT {

    /** The base path a privacy request is answered at. */
    private static final String PRIVACY = "/api/privacy/subjects/";

    /** The token entity's name, as an exported record reports it. */
    private static final String TOKEN_TYPE = "RefreshToken";

    /** The device the seeded token carries. */
    private static final String DEVICE = "Pixel 9";

    /** The replacement an anonymizing erasure writes over the device. */
    private static final String ERASED_DEVICE = "unknown";

    /** The response shape every privacy read is decoded into. */
    private static final ParameterizedTypeReference<Map<String, Object>> MAP_BODY
        = new ParameterizedTypeReference<>() {};

    /** The HTTP test client bound to the running server. */
    @Autowired
    private RestTestClient client;

    /** Mints the bearer token the administrator calls with. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** Seeds the customers. */
    @Autowired
    private CustomerRepository customerRepository;

    /** Seeds the token table that holds the subject's identifier as a plain value. */
    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Test
    void shouldReachTableKeyedByPlainIdentifierWhenSubjectIsExported() {

        final UUID customer = seedCustomer();
        final UUID token = seedToken(customer);

        try {

            final Map<String, Object> tokenRecord = recordOf(exportOf(customer), TOKEN_TYPE);

            assertThat(valuesOf(tokenRecord)).containsEntry("deviceName", DEVICE);
        } finally {

            refreshTokenRepository.deleteById(token);
            customerRepository.deleteById(customer);
        }
    }

    @Test
    void shouldClearTableKeyedByPlainIdentifierWhenSubjectIsErased() {

        final UUID customer = seedCustomer();
        final UUID token = seedToken(customer);

        try {

            erase(customer);

            assertThat(refreshTokenRepository.findById(token)).get()
                .extracting(RefreshTokenEntity::getDeviceName)
                .isEqualTo(ERASED_DEVICE);
        } finally {

            refreshTokenRepository.deleteById(token);
            customerRepository.deleteById(customer);
        }
    }

    @Test
    void shouldLeaveAnotherSubjectsTokenAloneWhenSubjectIsErased() {

        final UUID customer = seedCustomer();
        final UUID other = seedCustomer();
        final UUID otherToken = seedToken(other);

        try {

            erase(customer);

            assertThat(refreshTokenRepository.findById(otherToken)).get()
                .extracting(RefreshTokenEntity::getDeviceName)
                .isEqualTo(DEVICE);
        } finally {

            refreshTokenRepository.deleteById(otherToken);
            customerRepository.deleteById(other);
            customerRepository.deleteById(customer);
        }
    }

    private RestTestClient admin() {

        return client.mutate()
            .defaultHeader("Authorization", "Bearer " + jwtTestFactory.mintForSubject("privacy-admin", "ADMIN"))
            .build();
    }

    private UUID seedCustomer() {

        return customerRepository.save(CustomerEntity.builder().name("Ada").email("ada@example.com").build()).getId();
    }

    private UUID seedToken(final UUID customer) {

        return refreshTokenRepository.save(RefreshTokenEntity.builder().customerId(customer).deviceName(DEVICE).build())
            .getId();
    }

    private List<Map<String, Object>> exportOf(final UUID customer) {

        final Map<String,
            Object> export = admin().get()
                .uri(PRIVACY + customer + "/export")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(MAP_BODY)
                .returnResult()
                .getResponseBody();
        assertThat(export).isNotNull();
        return recordsOf(export);
    }

    private void erase(final UUID customer) {

        admin().post()
            .uri(PRIVACY + customer + "/erase")
            .body(Map.of("strategy", "ANONYMIZE"))
            .exchange()
            .expectStatus()
            .isOk();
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
            .filter(record -> entityType.equals(record.get("entityType")))
            .findFirst()
            .orElseThrow(() -> new AssertionError("No exported record for entity type " + entityType));
    }
}
