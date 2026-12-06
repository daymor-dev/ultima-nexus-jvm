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
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Enqueues background jobs and answers where they stand, on the blocking
 * stack.
 *
 * <p>
 * The port producers and clients call. Enqueuing joins the caller's
 * transaction when there is one, so a job asked for by a change that rolls
 * back is never recorded, and one asked for by a change that commits is never
 * lost.
 * </p>
 *
 * <p>
 * A job belongs to the tenant the caller is bound to when it enqueues, and the
 * worker runs it under that tenant; a job enqueued with no tenant runs with
 * none. The reads, retries and cancels answer only the caller's tenant's jobs,
 * so one tenant never sees, retries or cancels another's. Keys, dedupe keys,
 * per-key ordering and replacement are each tenant's own.
 * </p>
 *
 * {@snippet :
 *
 * Job job = jobQueue.enqueue(JobRequest.of("report.render", reportId, "{}").withDedupeKey(reportId));
 *
 * List<Job> history = jobQueue.jobs("report.render", reportId);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveJobQueuePort
 * @since  0.9.0
 */
public interface JobQueuePort {

    /**
     * Records a job, or returns the one already recorded under its dedupe
     * key.
     *
     * {@snippet :
     *
     * Job job = jobQueue.enqueue(JobRequest.of("report.render", reportId, "{}"));
     * }
     *
     * @param  request                  what to do.
     * @return                          the recorded job.
     * @throws IllegalArgumentException when no handler declares the request's
     *                                  kind.
     */
    Job enqueue(JobRequest request);

    /**
     * Returns every job of a kind recorded for a key.
     *
     * {@snippet :
     *
     * List<Job> jobs = jobQueue.jobs("track.transcode", trackId);
     * }
     *
     * @param  kind the kind of work.
     * @param  key  the subject.
     * @return      the jobs, newest first.
     */
    List<Job> jobs(String kind, String key);

    /**
     * Returns the newest job of a kind for each of several keys, keyed by key.
     *
     * <p>
     * Answers a listing — "where does each of these tracks' conversion stand" — with one read instead of one
     * {@link #jobs(String, String)} per row. A key with no job has no entry.
     * </p>
     *
     * {@snippet :
     *
     * Map<String, Job> latest = jobQueue.latest("track.transcode", trackIds);
     * }
     *
     * @param  kind the kind of work.
     * @param  keys the subjects.
     * @return      the newest job per key that has one.
     */
    Map<String, Job> latest(String kind, Collection<String> keys);

    /**
     * Returns one job.
     *
     * {@snippet :
     *
     * Optional<Job> job = jobQueue.find(jobId);
     * }
     *
     * @param  id the job identifier.
     * @return    the job, or empty when it does not exist.
     */
    Optional<Job> find(String id);

    /**
     * Gives a failed job a fresh set of attempts, due now.
     *
     * {@snippet :
     *
     * boolean requeued = jobQueue.retry(jobId).isPresent();
     * }
     *
     * @param  id the job identifier.
     * @return    the requeued job, or empty when there is no failed job with
     *            that identifier.
     */
    Optional<Job> retry(String id);

    /**
     * Withdraws a job that has not started.
     *
     * {@snippet :
     *
     * boolean withdrawn = jobQueue.cancel(jobId).isPresent();
     * }
     *
     * @param  id the job identifier.
     * @return    the cancelled job, or empty when there is no waiting job
     *            with that identifier.
     */
    Optional<Job> cancel(String id);
}
