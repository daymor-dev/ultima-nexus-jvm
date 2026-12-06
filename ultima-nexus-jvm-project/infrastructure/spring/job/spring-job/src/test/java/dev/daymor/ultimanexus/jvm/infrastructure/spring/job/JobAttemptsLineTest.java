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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.job;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobClaim;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReasonedJobException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The line a failed attempt is reported with names the reason and, for a failure without a reason of its own, the
 * innermost cause, so an operator is never left with a bare "failed".
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JobAttemptsLineTest {

    /** The moment of the claim. */
    private static final Instant NOW = Instant.parse("2026-11-19T10:00:00Z");

    /** The claim of the attempt that failed. */
    private static final JobClaim CLAIM = new JobClaim(
        new Job("job-1", JobRequest.of("ai.enrichment", "tags", "1|a"), JobState.RUNNING, 1, null, NOW, NOW), "token");

    @Test
    void shouldNameTheInnermostCauseWhenTheFailureHasNoReasonOfItsOwn() {

        final RuntimeException failure
            = new IllegalStateException("call failed", new IllegalArgumentException("503 . high demand\nsecond line"));

        assertThat(JobAttempts.line(CLAIM, JobOutcome.RETRY_SCHEDULED, failure)).startsWith("Job job-1 of kind")
            .contains("failed on attempt 1")
            .endsWith("call failed [cause: IllegalArgumentException: 503 . high demand]");
    }

    @Test
    void shouldReportOnlyTheSanitizedReasonWhenTheFailureNamedIt() {

        final RuntimeException failure = new ReasonedJobException("ultima-nexus.run.failure.ai-provider-unavailable",
            "The AI provider is overloaded: high demand", new IllegalStateException("GET https://x.test?key=SECRET"));

        assertThat(JobAttempts.line(CLAIM, JobOutcome.GAVE_UP, failure))
            .contains("[ultima-nexus.run.failure.ai-provider-unavailable] The AI provider is overloaded")
            .doesNotContain("SECRET", "[cause:");
    }

    @Test
    void shouldAddNothingWhenTheFailureHasNoCause() {

        assertThat(JobAttempts.line(CLAIM, JobOutcome.GAVE_UP, new IllegalStateException("plain"))).endsWith(": plain");
    }
}
