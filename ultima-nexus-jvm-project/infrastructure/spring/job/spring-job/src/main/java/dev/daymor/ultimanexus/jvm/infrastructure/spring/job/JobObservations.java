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

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.job.JobClaim;

/**
 * Observes one attempt of one background job with Micrometer.
 *
 * <p>
 * One observation per attempt, named {@value #NAME}, tagged with the job's
 * kind and — once it ends — its outcome. With Spring Boot's actuator present
 * it becomes a timer (attempt count and duration per kind and outcome) and a
 * trace span the handler's own calls nest under; without a registry it costs
 * nothing. Both workers use it, so the blocking and the reactive stack report
 * the same metric.
 * </p>
 *
 * {@snippet :
 *
 * Observation observation = JobObservations.start(registry, claim);
 * JobObservations.stop(observation, JobOutcome.SUCCEEDED, null);
 * }
 *
 * @author Malcolm Rozé
 * @see    JobOutcome
 * @since  0.9.0
 */
public final class JobObservations {

    /** The observation's name, and the timer's once converted to a metric. */
    public static final String NAME = "ultima.nexus.job";

    /** The low-cardinality key naming the job's kind. */
    public static final String KIND = "job.kind";

    /** The low-cardinality key naming how the attempt ended. */
    public static final String OUTCOME = "job.outcome";

    /** The high-cardinality key naming the job, kept off metrics and on spans. */
    public static final String JOB_ID = "job.id";

    /** The high-cardinality key numbering the attempt. */
    public static final String ATTEMPT = "job.attempt";

    private JobObservations() {

        // Not instantiable
    }

    /**
     * Starts observing an attempt.
     *
     * {@snippet :
     *
     * Observation observation = JobObservations.start(registry, claim);
     * }
     *
     * @param  registry the registry to report to.
     * @param  claim    the claimed job.
     * @return          the started observation.
     */
    public static Observation start(final ObservationRegistry registry, final JobClaim claim) {

        return Observation.createNotStarted(NAME, registry)
            .contextualName("job " + claim.job().kind())
            .lowCardinalityKeyValue(KIND, claim.job().kind())
            .highCardinalityKeyValue(JOB_ID, claim.job().id())
            .highCardinalityKeyValue(ATTEMPT, String.valueOf(claim.job().attempts()))
            .start();
    }

    /**
     * Stops observing an attempt, recording how it ended.
     *
     * {@snippet :
     *
     * JobObservations.stop(observation, JobOutcome.GAVE_UP, failure);
     * }
     *
     * @param observation the observation started for the attempt.
     * @param outcome     how the attempt ended.
     * @param failure     what the attempt failed with, or {@code null} when it
     *                    did not fail.
     */
    public static
        void stop(final Observation observation, final JobOutcome outcome, final @Nullable Throwable failure) {

        observation.lowCardinalityKeyValue(OUTCOME, outcome.tagValue());

        if (failure != null) {

            observation.error(failure);
        }
        observation.stop();
    }
}
