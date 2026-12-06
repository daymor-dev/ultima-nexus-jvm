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

package dev.daymor.ultimanexus.jvm.application.contract.job;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * Where a background job stands, as a client may read it.
 *
 * <p>
 * The public face of a {@link Job}: its state, how many attempts it took and why the last one failed —
 * and nothing else. The job's identifier, key and payload stay on the server, because they name internal
 * records a client has no business addressing; an endpoint reporting on work it scheduled answers this
 * rather than the job itself. The generated endpoint reporting on a background file derivation answers
 * it as {@code {"state":"SUCCEEDED","attempts":1,"lastError":null}}.
 * </p>
 *
 * {@snippet :
 *
 * JobStatus status = jobQueue.jobs("recording.artworkBackdrop.derive", recordingId.toString())
 *     .stream()
 *     .findFirst()
 *     .map(JobStatus::of)
 *     .orElseThrow();
 *
 * boolean done = status.state() == JobState.SUCCEEDED;
 * }
 *
 * @param  state     where the job stands.
 * @param  attempts  how many times a worker has claimed it.
 * @param  lastError why the last attempt failed, or {@code null} when none has.
 * @author           Malcolm Rozé
 * @see              Job
 * @since            0.9.0
 */
public record JobStatus(JobState state, int attempts, @Nullable String lastError) {

    /**
     * Canonical constructor enforcing the required components.
     *
     * @param state     the job state.
     * @param attempts  the attempt count.
     * @param lastError the last failure reason, or {@code null}.
     */
    public JobStatus {

        Objects.requireNonNull(state, "state");
    }

    /**
     * Returns what a client may read of a job.
     *
     * {@snippet :
     *
     * JobStatus status = JobStatus.of(job);
     * }
     *
     * @param  job the recorded job.
     * @return     its state, attempts and last failure reason.
     */
    public static JobStatus of(final Job job) {

        return new JobStatus(job.state(), job.attempts(), job.lastError());
    }
}
