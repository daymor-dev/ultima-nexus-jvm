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

package dev.daymor.ultimanexus.jvm.configuration.spring.admin;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.job.RunCount;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunHandle;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunProgress;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunRef;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunReport;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunState;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRunDetail;
import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonSerializer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves every answer of the operator routes can be written by DSL-JSON, the serializer an application answers with
 * when it picks it: the route tests use Jackson and so cannot see a type DSL-JSON has no writer for (the live route
 * answered 500).
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DslJsonAdminViewsTest {

    /** The framework's DSL-JSON serializer, with the converters an application gets from its auto-configuration. */
    private final DslJsonSerializer serializer = new DslJsonSerializer();

    private String written(final Object value) {

        return new String(serializer.serialize(value), StandardCharsets.UTF_8);
    }

    @Test
    void shouldWriteTheScheduleListingWithTheLastRunAndItsDetail() {

        final RunView last = new RunView("SUCCEEDED", AdminFixtures.STARTED_TEXT, AdminFixtures.RUN_MILLIS, null,
            AdminFixtures.NOTHING_PENDING_VIEW, null, null);
        final List<ScheduleView> listing
            = List.of(new ScheduleView("a", "FIXED_DELAY", true, false, "PT15M", AdminFixtures.STARTED_TEXT, last),
                new ScheduleView("b", "CRON", true, false, null, null, null));

        assertThat(written(listing)).contains("\"lastRun\":{\"outcome\":\"SUCCEEDED\"")
            .contains("\"reason\":\"NOTHING_PENDING\"")
            .contains("\"counts\":{\"batches\":0,\"queued\":0}");
    }

    @Test
    void shouldWriteTheRunNowAnswerWithAndWithoutDetail() {

        assertThat(
            written(new RunView("FAILED", AdminFixtures.STARTED_TEXT, AdminFixtures.RUN_MILLIS, "x", null, null, null)))
            .contains("\"outcome\":\"FAILED\"");
        assertThat(written(new RunDetailView("QUOTA_EXHAUSTED", "k", Map.of(), AdminFixtures.STARTED_TEXT)))
            .contains("\"resumeAt\":\"" + AdminFixtures.STARTED_TEXT + "\"");
    }

    @Test
    void shouldWriteTheTypedErrorAndTheJobCounts() {

        assertThat(written(AdminError.scheduleRunning())).contains("\"code\":\"schedule-running\"");
        assertThat(written(new JobCounts(Map.of("PENDING", 2L)))).contains("\"PENDING\":2");
    }

    @Test
    void shouldWriteTheRunReportWithItsDetailAndTheRunViews() {

        final RunRef run = RunRef.of(new RunHandle(RunHandle.ENRICHMENT, "track-tags", FakeSchedules.STARTED_AT, 2));
        final RunProgress progress = new RunProgress(RunState.DONE, new RunCount(2, 2, 0), new RunCount(10, 10, 0),
            FakeSchedules.STARTED_AT, FakeSchedules.STARTED_AT.plusSeconds(3));
        final ScheduleRunDetail detail
            = ScheduleRunDetail.quotaExhausted(AdminFixtures.NONE_QUEUED, FakeSchedules.STARTED_AT);

        final String report = written(RunReport.of(run, progress, detail, FakeSchedules.STARTED_AT));

        assertThat(report).contains("\"run\":{\"id\":\"" + run.id() + "\"")
            .contains("\"state\":\"DONE\"")
            .contains("\"messageKey\":\"ultima-nexus.run.state.done\"")
            .contains("\"batches\":{\"planned\":2,\"done\":2,\"failed\":0}")
            .contains("\"elapsedMillis\":3000")
            .contains("\"reason\":\"QUOTA_EXHAUSTED\"")
            .contains("\"follows\":null");
        assertThat(written(RunReport.of(run, progress, null, FakeSchedules.STARTED_AT).withFollows(run)))
            .contains("\"follows\":{\"id\":\"" + run.id() + "\"");
        assertThat(written(new RunStartedView(run, RunReport.of(run, progress, null, FakeSchedules.STARTED_AT))))
            .contains("\"report\":{");
        assertThat(written(RunInProgressView.of(run))).contains("\"code\":\"run-in-progress\"").contains("\"run\":{");
    }
}
