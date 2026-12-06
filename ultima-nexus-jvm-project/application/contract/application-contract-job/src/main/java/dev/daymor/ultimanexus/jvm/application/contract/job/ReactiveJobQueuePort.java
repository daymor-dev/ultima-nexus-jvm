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

import java.util.Collection;
import java.util.concurrent.Flow;

/**
 * Enqueues background jobs and answers where they stand, without blocking.
 *
 * <p>
 * The reactive peer of {@link JobQueuePort}, with the same semantics: an
 * enqueue joins the caller's reactive transaction when the caller's context
 * carries one, and the job belongs to the tenant the caller's context carries.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Job> job = jobQueue.enqueue(JobRequest.of("track.transcode", trackId, fileId));
 * }
 *
 * @author Malcolm Rozé
 * @see    JobQueuePort
 * @since  0.9.0
 */
public interface ReactiveJobQueuePort {

    /**
     * Records a job, or returns the one already recorded under its dedupe
     * key.
     *
     * {@snippet :
     *
     * Flow.Publisher<Job> job = jobQueue.enqueue(request);
     * }
     *
     * @param  request what to do.
     * @return         the recorded job; signals
     *                 {@link IllegalArgumentException} when no handler
     *                 declares the request's kind.
     */
    Flow.Publisher<Job> enqueue(JobRequest request);

    /**
     * Returns every job of a kind recorded for a key.
     *
     * {@snippet :
     *
     * Flow.Publisher<Job> jobs = jobQueue.jobs("track.transcode", trackId);
     * }
     *
     * @param  kind the kind of work.
     * @param  key  the subject.
     * @return      the jobs, newest first.
     */
    Flow.Publisher<Job> jobs(String kind, String key);

    /**
     * Returns the newest job of a kind for each of several keys.
     *
     * <p>
     * Answers a listing with one read instead of one {@link #jobs(String, String)} per row. A key with no job
     * emits nothing.
     * </p>
     *
     * {@snippet :
     *
     * Flow.Publisher<Job> latest = jobQueue.latest("track.transcode", trackIds);
     * }
     *
     * @param  kind the kind of work.
     * @param  keys the subjects.
     * @return      at most one job per key, in no particular order.
     */
    Flow.Publisher<Job> latest(String kind, Collection<String> keys);

    /**
     * Returns one job.
     *
     * {@snippet :
     *
     * Flow.Publisher<Job> job = jobQueue.find(jobId);
     * }
     *
     * @param  id the job identifier.
     * @return    the job, empty when it does not exist.
     */
    Flow.Publisher<Job> find(String id);

    /**
     * Gives a failed job a fresh set of attempts, due now.
     *
     * {@snippet :
     *
     * Flow.Publisher<Job> requeued = jobQueue.retry(jobId);
     * }
     *
     * @param  id the job identifier.
     * @return    the requeued job, empty when there is no failed job with
     *            that identifier.
     */
    Flow.Publisher<Job> retry(String id);

    /**
     * Withdraws a job that has not started.
     *
     * {@snippet :
     *
     * Flow.Publisher<Job> withdrawn = jobQueue.cancel(jobId);
     * }
     *
     * @param  id the job identifier.
     * @return    the cancelled job, empty when there is no waiting job with
     *            that identifier.
     */
    Flow.Publisher<Job> cancel(String id);
}
