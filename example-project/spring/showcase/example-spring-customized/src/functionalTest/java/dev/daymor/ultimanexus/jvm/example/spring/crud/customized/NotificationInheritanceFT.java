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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test for the single-table JPA inheritance
 * mapping declared on {@link Notification}.
 *
 * <p>
 * Persists one {@link EmailNotificationEntity} and one
 * {@link SmsNotificationEntity} via JPA, then retrieves the email
 * row through the {@code GET /notifications/{id}} endpoint
 * generated for the parent {@code Notification} record. Verifies
 * Hibernate's single-table inheritance machinery + the
 * framework-generated adapter chain return the shared parent
 * attributes (id, subject, sentAt) transparently while the
 * discriminator column {@code notification_type} keeps the two
 * subclass rows distinct.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class NotificationInheritanceFT {

    /** Generated notifications endpoint. */
    private static final String NOTIFICATIONS_PATH = "/api/notifications";

    /** Subject of the seeded email notification. */
    private static final String EMAIL_SUBJECT = "Account verified";

    /** Recipient address on the seeded email notification. */
    private static final String EMAIL_ADDRESS = "user@example.com";

    /** Subject of the seeded SMS notification. */
    private static final String SMS_SUBJECT = "Your code: 123456";

    /** Recipient phone number on the seeded SMS notification. */
    private static final String SMS_PHONE = "+1-555-0100";

    /** HTTP status code for OK responses. */
    private static final int HTTP_OK = 200;

    /** REST test client wired to the running application. */
    @Autowired
    private RestTestClient client;

    /** Entity manager factory used to seed and clean test data. */
    @Autowired
    private EntityManagerFactory emf;

    /** ID of the seeded email-notification row used by the GET assertion. */
    private UUID emailId;

    @BeforeEach
    void setUp() {

        try (EntityManager em = emf.createEntityManager()) {

            em.getTransaction().begin();
            em.createQuery("delete from NotificationEntity").executeUpdate();
            final EmailNotificationEntity email = EmailNotificationEntity.builder()
                .subject(EMAIL_SUBJECT)
                .sentAt(Instant.now())
                .emailAddress(EMAIL_ADDRESS)
                .build();
            em.persist(email);
            em.persist(SmsNotificationEntity.builder()
                .subject(SMS_SUBJECT)
                .sentAt(Instant.now())
                .phoneNumber(SMS_PHONE)
                .build());
            em.getTransaction().commit();
            emailId = email.getId();
        }
    }

    @Test
    void shouldRetrieveEmailNotificationThroughGeneratedNotificationsEndpoint() {

        final Map<String,
            Object> response = client.get()
                .uri(NOTIFICATIONS_PATH + "/" + emailId)
                .exchange()
                .expectStatus()
                .isEqualTo(HTTP_OK)
                .expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                .returnResult()
                .getResponseBody();

        assertThat(response).isNotNull();
        assertThat(response.get("id")).isEqualTo(emailId.toString());
        assertThat(response.get("subject")).isEqualTo(EMAIL_SUBJECT);
        assertThat(response.get("sentAt")).isNotNull();
    }
}
