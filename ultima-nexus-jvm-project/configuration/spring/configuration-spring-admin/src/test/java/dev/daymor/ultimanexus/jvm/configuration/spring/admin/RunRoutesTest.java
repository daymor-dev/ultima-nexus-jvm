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

package dev.daymor.ultimanexus.jvm.configuration.spring.admin;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.application.contract.job.RunHandle;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunProgress;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunRef;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunReport;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunState;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The shared rules of the routes that start and follow a run: which identifiers are followed and what is answered.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RunRoutesTest {

    /** The moment the routes read. */
    private static final Instant NOW = Instant.parse("2026-11-18T12:00:00Z");

    /** How long a run can be followed. */
    private static final Duration RETENTION = Duration.ofHours(1);

    /** The name of the source. */
    private static final String SOURCE = "track-tags";

    /** Text that is not an identifier. */
    private static final String GARBAGE = "garbage";

    /** The routes under test. */
    private final RunRoutes routes = new RunRoutes(Clock.fixed(NOW, ZoneOffset.UTC), RETENTION);

    private String idStartedAt(final Instant startedAt) {

        return routes.ref(RunHandle.ENRICHMENT, SOURCE, startedAt, 2).id();
    }

    @Test
    void shouldFollowRunOfTheWorkThePathNames() {

        final RunRoutes.Lookup lookup = routes.lookup(RunHandle.ENRICHMENT, SOURCE, idStartedAt(NOW.minusSeconds(30)));

        assertThat(lookup.isRefused()).isFalse();
        assertThat(lookup.accepted().name()).isEqualTo(SOURCE);
        assertThat(lookup.accepted().batches()).isEqualTo(2);
    }

    @Test
    void shouldAnswerBadRequestForTextThatIsNotAnIdentifier() {

        final RunRoutes.Lookup lookup = routes.lookup(RunHandle.ENRICHMENT, SOURCE, GARBAGE);

        assertThat(lookup.isRefused()).isTrue();
        assertThat(lookup.answer().getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(lookup.answer().getBody()).isEqualTo(AdminError.invalidRunId());
    }

    @Test
    void shouldAnswerNotFoundForRunOfOtherWorkSoNothingAboutItIsLearned() {

        final String id = idStartedAt(NOW.minusSeconds(30));

        assertThat(routes.lookup(RunHandle.ENRICHMENT, "other", id).answer().getStatusCode())
            .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(routes.lookup(RunHandle.EMBEDDING, SOURCE, id).answer().getBody())
            .isEqualTo(AdminError.runNotFound());
    }

    @Test
    void shouldAnswerNotFoundForRunOlderThanTheRetention() {

        final RunRoutes.Lookup expired
            = routes.lookup(RunHandle.ENRICHMENT, SOURCE, idStartedAt(NOW.minus(RETENTION).minusSeconds(1)));
        final RunRoutes.Lookup edge = routes.lookup(RunHandle.ENRICHMENT, SOURCE, idStartedAt(NOW.minus(RETENTION)));

        assertThat(expired.answer().getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(edge.isRefused()).isFalse();
    }

    @Test
    void shouldCapTheBatchesOfHandle() {

        assertThat(
            routes.ref(RunHandle.ENRICHMENT, SOURCE, NOW, RunHandle.MAX_BATCHES * 2).handle().orElseThrow().batches())
            .isEqualTo(RunHandle.MAX_BATCHES);
    }

    @Test
    void shouldAnswerTheReportOfTheProgress() {

        final RunRef run = routes.ref(RunHandle.ENRICHMENT, SOURCE, NOW, 0);

        final ResponseEntity<Object> response = routes.answer(run, RunProgress.notNeeded(NOW), null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isInstanceOfSatisfying(RunReport.class, report -> {

            assertThat(report.state()).isEqualTo(RunState.NOT_NEEDED);
            assertThat(report.messageKey()).isEqualTo("ultima-nexus.run.state.not-needed");
            assertThat(report.run()).isEqualTo(run);
        });
    }

    @Test
    void shouldRefuseAskingForTheWrongSideOfLookup() {

        assertThatThrownBy(() -> routes.lookup(RunHandle.ENRICHMENT, SOURCE, GARBAGE).accepted())
            .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> routes.lookup(RunHandle.ENRICHMENT, SOURCE, idStartedAt(NOW)).answer())
            .isInstanceOf(IllegalStateException.class);
    }
}
