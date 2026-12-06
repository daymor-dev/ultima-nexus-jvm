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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.enrichment;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnqueueResult;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.ReprocessResult;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.ReprocessStarted;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunAttempts;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunCount;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunFailure;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunProgress;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunReport;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunState;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRunDetail;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.SweepResult;
import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonSerializer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves every answer of the enrichment routes can be written by DSL-JSON, which the route tests (Jackson) cannot see.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DslJsonEnrichmentViewsTest {

    /** When the test runs started. */
    private static final String STARTED = "2026-11-18T10:00:00Z";

    /** The prefix of a run in the JSON. */
    private static final String RUN_PREFIX = "\"run\":{\"id\":\"";

    /** The source name. */
    private static final String NAME = "track-tags";

    /** A batch size. */
    private static final int BATCH = 20;

    /** Batches per run. */
    private static final int BATCHES = 5;

    /** The framework's DSL-JSON serializer, with the converters an application gets from its auto-configuration. */
    private final DslJsonSerializer serializer = new DslJsonSerializer();

    private String written(final Object value) {

        return new String(serializer.serialize(value), StandardCharsets.UTF_8);
    }

    @Test
    void shouldWriteTheSweepAndEnqueueAnswers() {

        final Instant resume = Instant.parse("2026-11-18T00:00:00Z");

        assertThat(written(SweepView.of(SweepResult.nothingPending(NAME), RunRefs.ANY_RUN)))
            .contains("\"reason\":\"NOTHING_PENDING\"")
            .contains(RUN_PREFIX + RunRefs.ANY_RUN.id() + "\",\"kind\":\"ENRICHMENT\",\"name\":\"genres\"}");
        assertThat(written(EnqueueView.of(EnqueueResult.nothingPending(NAME, 2), RunRefs.ANY_RUN)))
            .contains("\"skipped\":2");
        assertThat(written(new EnqueueView(NAME, "QUOTA_EXHAUSTED", 0, 0, 0, 1, resume, RunRefs.ANY_RUN)))
            .contains(resume.toString());
    }

    @Test
    void shouldWriteTheReprocessAnswerAndTheNotFoundBody() {

        assertThat(written(ReprocessStarted.of(ReprocessResult.nothingToDo(1), RunRefs.ANY_RUN)))
            .contains("\"reason\":\"NOTHING_TO_DO\"")
            .contains("\"skippedReverted\":1")
            .contains(RUN_PREFIX + RunRefs.ANY_RUN.id() + "\"");
        assertThat(written(RowsNotFound.of(List.of("42")))).contains("\"ids\":[\"42\"]");
    }

    @Test
    void shouldWriteTheRunReport() {

        final Instant start = Instant.parse(STARTED);
        final RunProgress progress
            = new RunProgress(RunState.RUNNING, new RunCount(2, 1, 0), new RunCount(5, 3, 0), start, null);

        assertThat(written(RunReport.of(RunRefs.ANY_RUN, progress, null, start.plusSeconds(1))))
            .contains("\"state\":\"RUNNING\"")
            .contains("\"messageKey\":\"ultima-nexus.run.state.running\"")
            .contains("\"batches\":{\"planned\":2,\"done\":1,\"failed\":0}")
            .contains("\"rows\":{\"planned\":5,\"done\":3,\"failed\":0}")
            .contains("\"startedAt\":\"" + STARTED + "\"")
            .contains("\"elapsedMillis\":1000");
        assertThat(written(RunReport.of(RunRefs.ANY_RUN, RunProgress.notNeeded(start),
            ScheduleRunDetail.of(ScheduleRunDetail.Reason.NOTHING_PENDING, Map.of("batches", 0L)), start)))
            .contains("\"detail\":{\"reason\":\"NOTHING_PENDING\"")
            .contains("\"counts\":{\"batches\":0}");
    }

    @Test
    void shouldWriteTheAttemptsAndTheReasonOfTheRun() {

        final Instant start = Instant.parse(STARTED);
        final RunProgress progress = new RunProgress(RunState.RUNNING, new RunCount(1, 0, 0), new RunCount(2, 0, 0),
            start, null, new RunAttempts(2, 1, start.plusSeconds(300),
                new RunFailure("ultima-nexus.run.failure.ai-provider-unavailable", "The AI provider is busy.")));

        assertThat(written(RunReport.of(RunRefs.ANY_RUN, progress, null, start.plusSeconds(1))))
            .contains("\"attempts\":{\"highest\":2,\"retrying\":1,\"nextRetryAt\":\"2026-11-18T10:05:00Z\"")
            .contains("\"failure\":{\"messageKey\":\"ultima-nexus.run.failure.ai-provider-unavailable\"")
            .contains("\"message\":\"The AI provider is busy.\"");
        assertThat(written(RunReport.of(RunRefs.ANY_RUN, RunProgress.notNeeded(start), null, start)))
            .contains("\"attempts\":{\"highest\":0,\"retrying\":0");
    }

    @Test
    void shouldWriteTheSourceListing() {

        assertThat(written(Map.of("sources", List.of(new SourceView(NAME, 1, BATCH, BATCHES, List.of("title"))))))
            .contains("\"fields\":[\"title\"]");
    }
}
