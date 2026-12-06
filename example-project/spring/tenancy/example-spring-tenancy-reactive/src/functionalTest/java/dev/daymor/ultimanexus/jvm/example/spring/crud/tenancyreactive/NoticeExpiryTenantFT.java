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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancyreactive;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.TestPropertySource;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRun;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves a schedule on a {@code @TenantScoped} reactive entity runs once for every tenant the application's
 * {@code TenantDirectory} lists, each run carrying its tenant in its Reactor context, and never touches a tenant the
 * directory does not list.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = ReactiveStack.WEB_APPLICATION_TYPE)
@Import(PostgresContainerTestConfig.class)
@TestPropertySource(properties = {
    "ultima-nexus.security.filter-chain.enabled=false",
    // A cadence that never comes due during a test: only the explicit run below expires.
    "ultima-nexus.schedule.tasks.notice-expiry.cron=0 0 0 1 1 *"
})
class NoticeExpiryTenantFT {

    /** The schedule's name. */
    private static final String EXPIRY = "notice-expiry";

    /** A tenant the directory does not list. */
    private static final String UNLISTED = "initech";

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** The plain SQL access to the database the application writes. */
    @Autowired
    private DatabaseClient database;

    /** The port the schedule is registered on. */
    @Autowired
    private ScheduledTaskPort scheduledTaskPort;

    @BeforeEach
    void clearNotices() {

        database.sql("DELETE FROM notice").fetch().rowsUpdated().block();
    }

    @Test
    void shouldExpireTheNoticesOfEveryListedTenantWhenTheScheduleFires() {

        // Arrange
        final UUID acme = notice(TenantRequests.ACME);
        final UUID globex = notice(TenantRequests.GLOBEX);

        // Act
        final ScheduleRun run = scheduledTaskPort.runNow(EXPIRY).orElseThrow();

        // Assert
        assertThat(run.outcome()).as("every listed tenant had its run").isEqualTo(ScheduleOutcome.SUCCEEDED);
        assertThat(expired(acme)).isTrue();
        assertThat(expired(globex)).isTrue();
    }

    @Test
    void shouldNotTouchTheNoticesOfTheTenantTheDirectoryDoesNotList() {

        // Arrange
        final UUID unlisted = notice(UNLISTED);

        // Act
        final ScheduleRun run = scheduledTaskPort.runNow(EXPIRY).orElseThrow();

        // Assert
        assertThat(run.outcome()).isEqualTo(ScheduleOutcome.SUCCEEDED);
        assertThat(expired(unlisted)).as("no listed tenant's run reaches another tenant's rows").isFalse();
    }

    // The row is written around the application, under the tenant the test names: only a run of the schedule changes
    // it.
    private UUID notice(final String tenant) {

        final UUID id = UUID.randomUUID();

        database.sql("INSERT INTO notice (id, text, expired, tenant_id) VALUES (:id, :text, FALSE, :tenant)")
            .bind("id", id)
            .bind("text", "notice of " + tenant)
            .bind("tenant", tenant)
            .fetch()
            .rowsUpdated()
            .block();
        return id;
    }

    private boolean expired(final UUID id) {

        return Boolean.TRUE.equals(database.sql("SELECT expired FROM notice WHERE id = :id")
            .bind("id", id)
            .mapValue(Boolean.class)
            .one()
            .block());
    }
}
