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

/**
 * The statements every background-job store runs, one per transition.
 *
 * <p>
 * Shared by the relational and the reactive store, which both bind named
 * parameters, so the two stacks cannot drift into different transitions over
 * the same table. Each transition is a single conditional statement: the
 * condition a worker would otherwise check in Java — still pending, still
 * running under this claim — is in the {@code WHERE}, so the database decides
 * a race once and a stale decision is never written.
 * </p>
 *
 * <p>
 * {@code due_at} means one thing per state: while pending it is when the job
 * may first be claimed, which is how a retry's wait is kept; while running it
 * is when the claim's lease lapses. {@code seq} is the database-assigned
 * enqueue order, which per-key ordering and supersession compare rather than
 * application clocks.
 * </p>
 *
 * {@snippet :
 *
 * jdbcClient.sql(JobStatement.CLAIM.sql()).param("kind", kind).param("limit", 4);
 * }
 *
 * @author Malcolm Rozé
 * @see    JobReason
 * @since  0.9.0
 */
public enum JobStatement {

    /** Records a job; a second request of the same tenant with the same kind and dedupe key is left to the first. */
    INSERT(
        "INSERT INTO background_job (id, tenant_id, kind, job_key, dedupe_key, key_policy, payload, state, "
            + "attempts, due_at, enqueued_at, updated_at) VALUES (:id, :tenant, :kind, :key, :dedupeKey, :keyPolicy, "
            + ":payload, 'PENDING', 0, :dueAt, :now, :now) ON CONFLICT (tenant_id, kind, dedupe_key) DO NOTHING"),

    /**
     * Frees the dedupe key of every finished job of a kind, so a request under
     * a {@code WHILE_ACTIVE} scope collides only with a job still waiting or running.
     */
    RELEASE_DEDUPE(
        JobSqlFragments.UPDATE
            + "dedupe_key = NULL "
            + JobSqlFragments.OF_TENANT
            + "kind = :kind AND dedupe_key = :dedupeKey "
            + "AND state IN ('SUCCEEDED', 'FAILED', 'CANCELLED')"),

    /** Reads the job an enqueue recorded: the new row, or the one already recorded under the same dedupe key. */
    SELECT_ENQUEUED(
        JobSqlFragments.SELECT
            + "WHERE id = :id OR (tenant_id = :tenant AND kind = :kind AND dedupe_key = :dedupeKey)"),

    /**
     * Cancels every waiting job that a newer job of the same tenant for the
     * same kind and key replaces. A newer job that was itself cancelled
     * replaces nothing.
     */
    SUPERSEDE_WAITING(JobSqlFragments.SUPERSEDE),

    /** {@link #SUPERSEDE_WAITING} narrowed to the key a job was just enqueued for. */
    SUPERSEDE_KEY(JobSqlFragments.SUPERSEDE + " AND o.tenant_id = :tenant AND o.kind = :kind AND o.job_key = :key"),

    /** Hands back every running job of a kind whose lease has lapsed, or gives it up when its attempts are spent. */
    RECOVER_EXPIRED(
        JobSqlFragments.UPDATE
            + "state = CASE WHEN attempts >= :maxAttempts THEN 'FAILED' ELSE 'PENDING' END, due_at = :now, "
            + JobSqlFragments.RELEASE
            + "last_error = :reason WHERE kind = :kind AND state = 'RUNNING' AND due_at < :now"
            + JobSqlFragments.RETURNING),

    /**
     * Claims up to {@code :limit} due jobs of a kind, oldest first.
     *
     * <p>
     * {@code FOR UPDATE SKIP LOCKED} makes two workers claiming at once take
     * different rows instead of waiting on each other or taking the same one.
     * A job is passed over while its tenant's key has a job running or an
     * older one waiting, so one key's jobs run one at a time and in order. The
     * claim reads every tenant's jobs: it is the worker's own bookkeeping, and
     * each claimed job then runs under its own tenant.
     * </p>
     */
    CLAIM(
        JobSqlFragments.UPDATE
            + "state = 'RUNNING', attempts = attempts + 1, due_at = :leaseUntil, claim_token = :token, "
            + "updated_at = :now WHERE id IN (SELECT j.id FROM background_job j WHERE j.kind = :kind "
            + "AND j.state = 'PENDING' AND j.due_at <= :now AND NOT EXISTS (SELECT 1 FROM background_job b "
            + "WHERE b.tenant_id = j.tenant_id AND b.kind = j.kind AND b.job_key = j.job_key AND (b.state = 'RUNNING' "
            + "OR (b.state = 'PENDING' AND b.seq < j.seq))) ORDER BY j.seq LIMIT :limit FOR UPDATE SKIP LOCKED)"
            + JobSqlFragments.RETURNING),

    /** Records a claimed job done. */
    COMPLETE(
        JobSqlFragments.UPDATE
            + "state = 'SUCCEEDED', due_at = :now, "
            + JobSqlFragments.RELEASE
            + "last_error = NULL"
            + JobSqlFragments.STILL_CLAIMED),

    /** Returns a claimed job whose attempt failed to the queue, due at {@code :dueAt}. */
    RETRY_LATER(
        JobSqlFragments.UPDATE
            + "state = 'PENDING', due_at = :dueAt, "
            + JobSqlFragments.RELEASE
            + JobSqlFragments.RECORD_ERROR
            + JobSqlFragments.STILL_CLAIMED),

    /** Gives up on a claimed job. */
    GIVE_UP(
        JobSqlFragments.UPDATE
            + "state = 'FAILED', due_at = :now, "
            + JobSqlFragments.RELEASE
            + JobSqlFragments.RECORD_ERROR
            + JobSqlFragments.STILL_CLAIMED),

    /** Gives a tenant's failed job a fresh set of attempts, due now. */
    RETRY_FAILED(
        JobSqlFragments.UPDATE
            + "state = 'PENDING', attempts = 0, due_at = :now, "
            + JobSqlFragments.RELEASE
            + "last_error = NULL "
            + JobSqlFragments.OF_TENANT
            + "id = :id AND state = 'FAILED'"
            + JobSqlFragments.RETURNING),

    /** Cancels a tenant's job still waiting. */
    CANCEL(
        JobSqlFragments.UPDATE
            + "state = 'CANCELLED', "
            + JobSqlFragments.RELEASE
            + "last_error = :reason "
            + JobSqlFragments.OF_TENANT
            + "id = :id AND state = 'PENDING'"
            + JobSqlFragments.RETURNING),

    /** Deletes the jobs that succeeded or were cancelled before {@code :before}; failed ones are kept. */
    PURGE_FINISHED("DELETE FROM background_job WHERE state IN ('SUCCEEDED', 'CANCELLED') AND updated_at < :before"),

    /** Counts the jobs per state; a state with no job has no row. */
    COUNT_BY_STATE("SELECT state, COUNT(*) AS total FROM background_job GROUP BY state"),

    /** Reads every job of a tenant's kind for a key, newest first. */
    FIND_BY_KEY(
        JobSqlFragments.SELECT + JobSqlFragments.OF_TENANT + "kind = :kind AND job_key = :key ORDER BY seq DESC"),

    /**
     * Reads the newest job of a tenant's kind for each of {@code :keys}, a list expanded into the {@code IN} clause.
     */
    FIND_LATEST_BY_KEYS(
        JobSqlFragments.SELECT
            + "WHERE seq IN (SELECT MAX(seq) FROM background_job "
            + JobSqlFragments.OF_TENANT
            + "kind = :kind AND job_key IN (:keys) GROUP BY job_key)"),

    /** Reads one of a tenant's jobs. */
    FIND(JobSqlFragments.SELECT + JobSqlFragments.OF_TENANT + "id = :id");

    /** The statement's SQL, with named parameters. */
    private final String statement;

    JobStatement(final String statement) {

        this.statement = statement;
    }

    /**
     * Returns the statement's SQL, with named parameters.
     *
     * {@snippet :
     *
     * databaseClient.sql(JobStatement.FIND.sql()).bind("id", jobId);
     * }
     *
     * @return the SQL.
     */
    public String sql() {

        return statement;
    }
}
