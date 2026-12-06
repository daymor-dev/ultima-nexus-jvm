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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancy;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRun;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves that a {@code @Schedule} bulk action on a {@code @TenantScoped} entity runs once per tenant the application's
 * {@code TenantDirectory} lists, each run confined to its own tenant's rows.
 *
 * <p>
 * A schedule fires with no tenant, and the tenant-scoped store refuses to run without one: without the per-tenant run
 * the nightly expiry would fail on every firing and expire nothing. The directory lists {@code acme} and
 * {@code globex}; an invitation of a tenant it does not list is never touched, which shows that each run reaches only
 * the rows of the tenant bound around it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(PostgresContainerTestConfig.class)
@TestPropertySource(properties = {
    "ultima-nexus.security.filter-chain.enabled=false",
    // A cadence that never comes due during a test: only the explicit run below expires.
    "ultima-nexus.schedule.tasks.invitation-expiry.cron=0 0 0 1 1 *"
})
@ActiveProfiles("test")
class InvitationExpiryTenantFT {

    /** The name the nightly expiry is registered under. */
    private static final String EXPIRY = "invitation-expiry";

    /** The generated invitation collection endpoint. */
    private static final String INVITATIONS = "/api/invitations";

    /** One invitation. */
    private static final String BY_ID = INVITATIONS + "/{id}";

    /** A tenant the directory does not list. */
    private static final String UNLISTED = "initech";

    /** The JSON field holding whether an invitation expired. */
    private static final String EXPIRED = "expired";

    /** The JSON object an invitation answers. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {};

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    /** The scheduling port the generated registrar registered the expiry on. */
    @Autowired
    private ScheduledTaskPort scheduledTaskPort;

    @Test
    void shouldExpireTheInvitationsOfEveryListedTenantWhenTheScheduleFires() {

        // Arrange
        final String acme = invitationOf(BookingRows.ACME);
        final String globex = invitationOf(BookingRows.GLOBEX);

        // Act
        final ScheduleRun run = scheduledTaskPort.runNow(EXPIRY).orElseThrow();

        // Assert
        assertThat(run.outcome()).as("every listed tenant had its run").isEqualTo(ScheduleOutcome.SUCCEEDED);
        assertThat(isExpired(BookingRows.ACME, acme)).isTrue();
        assertThat(isExpired(BookingRows.GLOBEX, globex)).isTrue();
    }

    @Test
    void shouldNotTouchTheInvitationsOfTenantTheDirectoryDoesNotList() {

        // Arrange
        final String unlisted = invitationOf(UNLISTED);

        // Act
        final ScheduleRun run = scheduledTaskPort.runNow(EXPIRY).orElseThrow();

        // Assert
        assertThat(run.outcome()).isEqualTo(ScheduleOutcome.SUCCEEDED);
        assertThat(isExpired(UNLISTED, unlisted)).as("no listed tenant's run reaches another tenant's rows").isFalse();
    }

    private String invitationOf(final String tenant) {

        final Map<String,
            Object> created = client.post()
                .uri(INVITATIONS)
                .header(BookingRows.TENANT_HEADER, tenant)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("email", UUID.randomUUID() + "@example.com", EXPIRED, false))
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();
        assertThat(created).as("a created invitation answers its own representation").isNotNull();
        return String.valueOf(Objects.requireNonNull(created).get("id"));
    }

    private boolean isExpired(final String tenant, final String id) {

        final Map<String,
            Object> invitation = client.get()
                .uri(BY_ID, id)
                .header(BookingRows.TENANT_HEADER, tenant)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();
        return Boolean.TRUE.equals(Objects.requireNonNull(invitation).get(EXPIRED));
    }
}
