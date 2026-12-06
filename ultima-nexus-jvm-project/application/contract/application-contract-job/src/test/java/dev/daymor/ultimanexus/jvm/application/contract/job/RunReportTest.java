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

package dev.daymor.ultimanexus.jvm.application.contract.job;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link RunReport}, {@link RunRef} and {@link RunTiming}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RunReportTest {

    /** The kind of the run. */
    private static final String ENRICHMENT = "ENRICHMENT";

    /** The name of the run. */
    private static final String TAGS = "tags";

    /** A message longer than the limit, in characters. */
    private static final int OVER = 5;

    /** A collection name. */
    private static final String DOCS = "docs";

    /** The seconds after the start of a read. */
    private static final int READ_AFTER = 8;

    /** The seconds after the start of a late read. */
    private static final int LONG_AFTER = 60;

    /** Milliseconds in a second. */
    private static final int MILLIS = 1_000;

    /** When the run started. */
    private static final Instant START = Instant.parse("2026-11-18T10:00:00Z");

    @Test
    void shouldNameTheStateWithMessageKeyPerState() {

        assertThat(RunReport.keyOf(RunState.QUEUED)).isEqualTo("ultima-nexus.run.state.queued");
        assertThat(RunReport.keyOf(RunState.NOT_NEEDED)).isEqualTo("ultima-nexus.run.state.not-needed");
    }

    @Test
    void shouldMeasureRunThatGoesOnToTheMomentOfTheRead() {

        final RunProgress progress
            = new RunProgress(RunState.RUNNING, new RunCount(2, 1, 0), new RunCount(4, 2, 0), START, null);

        final RunReport report = RunReport.of(RunRef.of(new RunHandle(ENRICHMENT, TAGS, START, 2)), progress, null,
            START.plusSeconds(READ_AFTER));

        assertThat(report.timing().elapsedMillis()).isEqualTo(READ_AFTER * MILLIS);
        assertThat(report.timing().finishedAt()).isNull();
        assertThat(report.batches().remaining()).isEqualTo(1);
    }

    @Test
    void shouldMeasureEndedRunToItsEndAndNeverNegative() {

        final RunProgress progress = new RunProgress(RunState.DONE, new RunCount(1, 1, 0), new RunCount(1, 1, 0), START,
            START.minusSeconds(3));

        assertThat(RunTiming.of(progress, START.plusSeconds(LONG_AFTER)).elapsedMillis()).isZero();
    }

    @Test
    void shouldReadTheHandleBackFromTheReference() {

        final RunHandle handle = new RunHandle(RunHandle.EMBEDDING, DOCS, START, 1);

        assertThat(RunRef.of(handle).handle()).contains(handle);
        assertThat(new RunRef("garbage", RunHandle.EMBEDDING, DOCS).handle()).isEmpty();
    }

    @Test
    void shouldCarryTheAttemptsOfTheProgressAndKeepThemWhenFollowsIsSet() {

        final RunAttempts attempts = new RunAttempts(2, 1, START.plusSeconds(LONG_AFTER),
            new RunFailure("ultima-nexus.run.failure.ai-provider-unavailable", "Busy."));
        final RunProgress progress
            = new RunProgress(RunState.RUNNING, new RunCount(1, 0, 0), new RunCount(1, 0, 0), START, null, attempts);
        final RunRef run = RunRef.of(new RunHandle(ENRICHMENT, TAGS, START, 1));

        final RunReport report = RunReport.of(run, progress, null, START).withFollows(run);

        assertThat(report.attempts()).isEqualTo(attempts);
        assertThat(report.state()).isEqualTo(RunState.RUNNING);
        assertThat(RunReport.of(run, RunProgress.notNeeded(START), null, START).attempts()).isEqualTo(RunAttempts.NONE);
    }

    @Test
    void shouldRefuseWaitingBatchWithNoInstantToRetryAt() {

        assertThatThrownBy(() -> new RunAttempts(1, 1, null, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RunAttempts(-1, 0, null, null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldCutLongFailureMessage() {

        assertThat(new RunFailure(RunFailure.UNKNOWN_KEY, "x".repeat(RunFailure.MAX_MESSAGE + OVER)).message())
            .hasSize(RunFailure.MAX_MESSAGE);
    }

    @Test
    void shouldReadReportWithoutAttemptsAsWorkThatNeverFailed() {

        final RunRef run = RunRef.of(new RunHandle(ENRICHMENT, TAGS, START, 1));
        final RunTiming timing = new RunTiming(START, null, 0);

        final RunReport older = new RunReport(run, RunState.RUNNING, RunReport.keyOf(RunState.RUNNING), RunCount.NONE,
            RunCount.NONE, timing, null, null, null);

        assertThat(older.attempts()).isEqualTo(RunAttempts.NONE);
    }
}
