/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.action;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleKind;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRun;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * End-to-end functional test of the scheduled bulk action on the reactive stack.
 *
 * <p>
 * The application declares no {@code @EnableScheduling}: the reactive starter brings the scheduling configuration,
 * and the generated registrar hands the sweep's publisher to the scheduling port. The cadence is retuned by
 * the schedule's name, which is how an environment fires the nightly sweep every second here.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerTestConfig.class)
// Nothing here is secured over HTTP, so the filter chain has no rule to enforce.
@TestPropertySource(properties = {
    "ultima-nexus.security.filter-chain.enabled=false", "ultima-nexus.schedule.tasks.archive-sweep.cron=* * * * * *",
    // The clock may be mid-sweep when the test asks for one; both runs write the same flag, so they may overlap.
    "ultima-nexus.schedule.tasks.archive-sweep.overrun-policy=concurrent"
})
@ActiveProfiles("test")
class PlaylistSweepFT {

    /** The name the sweep is registered under. */
    private static final String SWEEP = "archive-sweep";

    /** How long the clock may take to fire the sweep. */
    private static final Duration SETTLE_TIMEOUT = Duration.ofSeconds(30);

    /** How often the store is polled while waiting. */
    private static final Duration POLL = Duration.ofMillis(200);

    /** Reads a stored playlist's flag. */
    private static final String SELECT = "SELECT archived FROM playlist WHERE id = :id";

    /** The generated reactive playlist service. */
    @Autowired
    private PlaylistService playlists;

    /** The scheduling port the generated registrar registered the sweep on. */
    @Autowired
    private ScheduledTaskPort scheduledTaskPort;

    /** Reads the stored rows. */
    @Autowired
    private DatabaseClient databaseClient;

    @Test
    void shouldArchiveEveryPlaylistWhenTheClockFiresTheSweep() {

        final UUID id = store("fires-on-its-own");

        await().atMost(SETTLE_TIMEOUT).pollInterval(POLL).untilAsserted(() -> assertThat(archived(id)).isTrue());
        assertThat(scheduledTaskPort.lastRun(SWEEP)).get()
            .extracting(ScheduleRun::outcome)
            .isEqualTo(ScheduleOutcome.SUCCEEDED);
    }

    @Test
    void shouldRegisterTheSweepOnTheCadenceTheEnvironmentConfigured() {

        final List<ScheduleDefinition> live = scheduledTaskPort.schedules();

        assertThat(live).filteredOn(definition -> SWEEP.equals(definition.name()))
            .singleElement()
            .satisfies(definition -> {

                assertThat(definition.kind()).isEqualTo(ScheduleKind.CRON);
                assertThat(definition.cron()).isEqualTo("* * * * * *");
            });
        assertThat(scheduledTaskPort.nextFireTime(SWEEP)).isPresent();
    }

    @Test
    void shouldRunTheSweepOnDemandWithoutHoldingTheCaller() {

        final UUID id = store("runs-on-demand");

        final ScheduleRun run = scheduledTaskPort.runNowAsync(SWEEP).toCompletableFuture().join().orElseThrow();

        assertThat(run.outcome()).isEqualTo(ScheduleOutcome.SUCCEEDED);
        assertThat(archived(id)).isTrue();
    }

    private UUID store(final String name) {

        final PlaylistEntity stored
            = ReactorFlow.toMono(playlists.save(PlaylistEntity.builder().name(name).plays(0).archived(false).build()))
                .block();

        assertThat(stored).isNotNull();
        return stored.getId();
    }

    private boolean archived(final UUID id) {

        final List<Map<String, Object>> rows
            = databaseClient.sql(SELECT).bind("id", id).fetch().all().collectList().block();

        assertThat(rows).hasSize(1);
        return Boolean.TRUE.equals(rows.getFirst().get("archived"));
    }
}
