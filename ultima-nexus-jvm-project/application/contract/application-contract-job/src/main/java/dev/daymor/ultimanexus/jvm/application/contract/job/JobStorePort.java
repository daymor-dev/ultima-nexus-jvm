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
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

/**
 * Records background jobs and every transition they make.
 *
 * <p>
 * The output port a relational or reactive backend implements. Every
 * transition is a compare-and-set — "claim it only if it is still pending",
 * "finish it only if it is still running under this claim" — carried out as
 * one conditional statement, so the database settles a race between two
 * workers or two instances once, instead of each deciding on a value that
 * may already be stale.
 * </p>
 *
 * <p>
 * Every job belongs to the tenant it was enqueued under, or to none. A key, a
 * dedupe key, per-key ordering and supersession are one tenant's own, and the
 * reads, retries and cancels answer only the given tenant's jobs; claims,
 * recovery, supersession and retention are the worker's own bookkeeping over
 * every tenant's jobs.
 * </p>
 *
 * {@snippet :
 *
 * List<JobClaim> claimed = store.claim("report.render", 4, now, now.plus(lease));
 *
 * claimed.forEach(claim -> store.complete(claim, Instant.now()));
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveJobStorePort
 * @since  0.9.0
 */
public interface JobStorePort {

    /**
     * Records a job, or finds the one already recorded under its dedupe key.
     *
     * <p>
     * Under {@link JobKeyPolicy#REPLACE}, older jobs of the same kind and key
     * still waiting are cancelled in the same call.
     * </p>
     *
     * {@snippet :
     *
     * Job job = store.enqueue(request, JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, Instant.now());
     * }
     *
     * @param  request     what to do, and whose job it is: {@link JobRequest#tenant()} is recorded as it is.
     * @param  keyPolicy   what the new job does to older waiting ones.
     * @param  dedupeScope whether the dedupe key of a finished job still collides: under
     *                     {@link JobDedupeScope#WHILE_ACTIVE} a finished job releases its key first.
     * @param  now         the current instant, when the job is first due unless the request says
     *                     {@link JobRequest#startAfter()}.
     * @return             the recorded job.
     */
    Job enqueue(JobRequest request, JobKeyPolicy keyPolicy, JobDedupeScope dedupeScope, Instant now);

    /**
     * Claims up to {@code limit} due jobs of a kind, oldest first.
     *
     * <p>
     * Rows another worker is claiming at the same moment are skipped rather than
     * waited on, and a job whose key already has a job running — or an older one
     * waiting — is passed over, so one key's jobs run one at a time and in order.
     * Each claimed job is running, its attempts counted, and its due time set to
     * {@code leaseUntil}.
     * </p>
     *
     * {@snippet :
     *
     * store.claim("report.render", 2, now, now.plus(Duration.ofMinutes(11)));
     * }
     *
     * @param  kind       the kind to claim.
     * @param  limit      how many at most; the worker's free capacity.
     * @param  now        the current instant.
     * @param  leaseUntil when the claims lapse if not ended first.
     * @return            the claims.
     */
    List<JobClaim> claim(String kind, int limit, Instant now, Instant leaseUntil);

    /**
     * Records a claimed job done.
     *
     * {@snippet :
     *
     * boolean recorded = store.complete(claim, Instant.now());
     * }
     *
     * @param  claim the claim.
     * @param  now   the current instant.
     * @return       whether the claim was still this worker's; {@code false} when the job had been handed to another.
     */
    boolean complete(JobClaim claim, Instant now);

    /**
     * Returns a claimed job whose attempt failed to the queue, due again later.
     *
     * {@snippet :
     *
     * store.retryLater(claim, now.plusSeconds(30), "store unavailable", now);
     * }
     *
     * @param  claim the claim.
     * @param  dueAt the earliest the next attempt may start.
     * @param  error why the attempt failed.
     * @param  now   the current instant.
     * @return       whether the claim was still this worker's.
     */
    boolean retryLater(JobClaim claim, Instant dueAt, String error, Instant now);

    /**
     * Gives up on a claimed job, keeping why.
     *
     * {@snippet :
     *
     * store.giveUp(claim, "not an audio file", Instant.now());
     * }
     *
     * @param  claim the claim.
     * @param  error why the job cannot succeed.
     * @param  now   the current instant.
     * @return       whether the claim was still this worker's.
     */
    boolean giveUp(JobClaim claim, String error, Instant now);

    /**
     * Hands back every running job of a kind whose lease has lapsed.
     *
     * <p>
     * A job running past its lease belongs to a worker that is gone. It returns
     * to the queue due now, or is given up when its attempts are spent: the
     * interrupted attempt was counted when it was claimed, which keeps a job that
     * crashes its worker every time from being retried forever.
     * </p>
     *
     * {@snippet :
     *
     * List<Job> recovered = store.recoverExpired("report.render", 5, Instant.now());
     * }
     *
     * @param  kind        the kind to recover.
     * @param  maxAttempts how many attempts a job of the kind gets.
     * @param  now         the current instant.
     * @return             the recovered jobs: pending again, or {@link JobState#FAILED}
     *                     when their attempts were spent.
     */
    List<Job> recoverExpired(String kind, int maxAttempts, Instant now);

    /**
     * Cancels every waiting job that a newer job for the same kind and key
     * replaces under {@link JobKeyPolicy#REPLACE}.
     *
     * <p>
     * Enqueuing already cancels what it replaces; this settles the jobs two
     * producers enqueued for the same key at the same moment, each unable to see
     * the other's before it committed.
     * </p>
     *
     * {@snippet :
     *
     * long cancelled = store.supersedeWaiting(Instant.now());
     * }
     *
     * @param  now the current instant.
     * @return     how many jobs were cancelled.
     */
    long supersedeWaiting(Instant now);

    /**
     * Deletes the jobs that succeeded or were cancelled before an instant.
     *
     * <p>
     * Failed jobs are kept: they are what an operator acts on.
     * </p>
     *
     * {@snippet :
     *
     * long purged = store.purgeFinished(Instant.now().minus(Duration.ofDays(7)));
     * }
     *
     * @param  finishedBefore the instant before which a finished job is deleted.
     * @return                how many jobs were deleted.
     */
    long purgeFinished(Instant finishedBefore);

    /**
     * Returns every job of a kind recorded for a key.
     *
     * {@snippet :
     *
     * store.findByKey("acme", "track.transcode", trackId);
     * }
     *
     * @param  tenant the tenant whose jobs are read, {@code null} for the jobs enqueued with none.
     * @param  kind   the kind of work.
     * @param  key    the subject.
     * @return        the jobs, newest first.
     */
    List<Job> findByKey(@Nullable String tenant, String kind, String key);

    /**
     * Returns the newest job of a kind recorded for each of several keys, in one statement.
     *
     * <p>
     * What a listing needs to show where each of its rows stands without asking once per row. A key with no
     * job has no entry.
     * </p>
     *
     * {@snippet :
     *
     * store.findLatestByKeys("acme", "track.transcode", List.of(firstTrackId, secondTrackId));
     * }
     *
     * @param  tenant the tenant whose jobs are read, {@code null} for the jobs enqueued with none.
     * @param  kind   the kind of work.
     * @param  keys   the subjects; none answers none without reading.
     * @return        at most one job per key, in no particular order.
     */
    List<Job> findLatestByKeys(@Nullable String tenant, String kind, Collection<String> keys);

    /**
     * Returns one job.
     *
     * {@snippet :
     *
     * store.find("acme", jobId);
     * }
     *
     * @param  tenant the tenant whose job is read, {@code null} for the jobs enqueued with none.
     * @param  id     the job identifier.
     * @return        the job, or empty when it does not exist.
     */
    Optional<Job> find(@Nullable String tenant, String id);

    /**
     * Gives a failed job a fresh set of attempts, due now.
     *
     * {@snippet :
     *
     * store.retryFailed("acme", jobId, Instant.now());
     * }
     *
     * @param  tenant the tenant whose job changes, {@code null} for the jobs enqueued with none.
     * @param  id     the job identifier.
     * @param  now    the current instant.
     * @return        the requeued job, empty when the tenant has no such job or it has not failed.
     */
    Optional<Job> retryFailed(@Nullable String tenant, String id, Instant now);

    /**
     * Cancels a job still waiting.
     *
     * {@snippet :
     *
     * store.cancel("acme", jobId, Instant.now());
     * }
     *
     * @param  tenant the tenant whose job changes, {@code null} for the jobs enqueued with none.
     * @param  id     the job identifier.
     * @param  now    the current instant.
     * @return        the cancelled job, empty when the tenant has no such job or it is not waiting.
     */
    Optional<Job> cancel(@Nullable String tenant, String id, Instant now);
}
