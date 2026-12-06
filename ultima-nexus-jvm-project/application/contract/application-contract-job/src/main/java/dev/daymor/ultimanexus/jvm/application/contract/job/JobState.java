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

/**
 * Where one background job stands.
 *
 * <p>
 * A job moves {@link #PENDING} → {@link #RUNNING} → {@link #SUCCEEDED}; a
 * failed attempt returns it to {@link #PENDING} with a later due time until
 * its attempts are spent, when it becomes {@link #FAILED}. A job still waiting
 * can be {@link #CANCELLED} — by a caller, or because a newer job for the same
 * key replaced it.
 * </p>
 *
 * {@snippet :
 *
 * if (job.state() == JobState.FAILED) {
 *
 *     jobQueue.retry(job.id());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    Job
 * @since  0.9.0
 */
public enum JobState {

    /** Waiting to be claimed once its due time has passed. */
    PENDING,

    /** Claimed by a worker, whose lease lapses at the job's due time. */
    RUNNING,

    /** Finished; no further attempt is made. */
    SUCCEEDED,

    /**
     * Given up after its attempts were spent, or at once for a failure no
     * retry can change.
     *
     * <p>
     * Kept rather than deleted, because it is the state an operator has to
     * act on: the last error says why, and a retry gives it fresh attempts.
     * </p>
     */
    FAILED,

    /** Withdrawn before it ran, by a caller or by a newer job for the same key. */
    CANCELLED
}
