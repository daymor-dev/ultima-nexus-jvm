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

import io.micrometer.observation.Observation;
import io.micrometer.observation.tck.TestObservationRegistry;
import io.micrometer.observation.tck.TestObservationRegistryAssert;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobClaim;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;

/**
 * Unit tests for {@link JobObservations}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JobObservationsTest {

    /** The kind the observed job belongs to. */
    private static final String KIND = "report.render";

    /** The claim every test observes. */
    private static final JobClaim CLAIM = new JobClaim(
        new Job("job-1", JobRequest.of(KIND, "report-1", ""), JobState.RUNNING, 1, null, Instant.EPOCH, Instant.EPOCH),
        "token-1");

    /** The registry the observations are reported to. */
    private final TestObservationRegistry registry = TestObservationRegistry.create();

    @Test
    void shouldTagTheKindAndOutcomeWhenTheAttemptEnds() {

        final Observation observation = JobObservations.start(registry, CLAIM);

        JobObservations.stop(observation, JobOutcome.SUCCEEDED, null);

        TestObservationRegistryAssert.assertThat(registry)
            .hasObservationWithNameEqualTo(JobObservations.NAME)
            .that()
            .hasLowCardinalityKeyValue(JobObservations.KIND, KIND)
            .hasLowCardinalityKeyValue(JobObservations.OUTCOME, "succeeded");
    }

    @Test
    void shouldRecordTheErrorWhenTheAttemptFailed() {

        final Observation observation = JobObservations.start(registry, CLAIM);

        JobObservations.stop(observation, JobOutcome.GAVE_UP, new IllegalStateException("broken"));

        TestObservationRegistryAssert.assertThat(registry)
            .hasObservationWithNameEqualTo(JobObservations.NAME)
            .that()
            .hasError();
    }
}
