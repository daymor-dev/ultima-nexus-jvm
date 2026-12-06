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

import java.util.Locale;

/**
 * How one attempt of a background job ended, as observed and logged.
 *
 * {@snippet :
 *
 * JobObservations.stop(observation, JobOutcome.RETRY_SCHEDULED, failure);
 * }
 *
 * @author Malcolm Rozé
 * @see    JobObservations
 * @since  0.9.0
 */
public enum JobOutcome {

    /** The handler finished and the job is recorded done. */
    SUCCEEDED,

    /** The attempt failed and the job is due again after its backoff. */
    RETRY_SCHEDULED,

    /** The attempt failed and the job is given up. */
    GAVE_UP,

    /**
     * The attempt ended but the claim was no longer this worker's — its lease
     * had lapsed and another worker took the job — so nothing was recorded.
     */
    CLAIM_LOST,

    /** The worker stopped mid-attempt and handed the job back, due at once. */
    HANDED_BACK,

    /**
     * The attempt ended but its outcome could not be recorded — the store
     * failed — so the job stays running until its lease hands it back.
     */
    UNRECORDED;

    /**
     * Returns the value this outcome is tagged with on an observation.
     *
     * {@snippet :
     *
     * String tag = JobOutcome.GAVE_UP.tagValue(); // "gave_up"
     * }
     *
     * @return the lower-case name.
     */
    public String tagValue() {

        return name().toLowerCase(Locale.ROOT);
    }
}
