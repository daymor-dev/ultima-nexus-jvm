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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.job;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobClaim;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDedupeScope;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobFailures;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobKeyPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobStorePort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobReason;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobStatement;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobTenants;

/**
 * Keeps background jobs in a relational table over {@link DatabaseClient},
 * without blocking.
 *
 * <p>
 * The reactive peer of the relational store, running the same shared
 * {@link JobStatement} — one conditional statement per transition — so the
 * two stacks cannot record different transitions over the same table. Every
 * publisher it returns keeps the subscriber's Reactor context, so an enqueue
 * made inside the caller's reactive transaction commits or rolls back with
 * it. Instants are stored as UTC timestamps without a zone.
 * </p>
 *
 * {@snippet :
 *
 * R2dbcJobStore store = new R2dbcJobStore(databaseClient);
 *
 * Flow.Publisher<JobClaim> claimed = store.claim("track.transcode", 1, now, now.plus(lease));
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveJobStorePort
 * @since  0.9.0
 */
public class R2dbcJobStore implements ReactiveJobStorePort {

    /** The bind and column name of a job identifier. */
    private static final String ID = "id";

    /** The bind name of the instant a job is due. */
    private static final String DUE_AT = "dueAt";

    /** The bind and column name of a kind. */
    private static final String KIND = "kind";

    /** The bind name of a key. */
    private static final String KEY = "key";

    /** The parameter naming several subjects at once. */
    private static final String KEYS = "keys";

    /** The bind name of the current instant. */
    private static final String NOW = "now";

    /** The bind name of a claim token. */
    private static final String TOKEN = "token";

    /** The bind name of a failure reason. */
    private static final String ERROR = "error";

    /** The bind name of a recorded reason. */
    private static final String REASON = "reason";

    /** The bind and column name of the payload. */
    private static final String PAYLOAD = "payload";

    /** The parameter naming the tenant a statement is confined to. */
    private static final String TENANT = "tenant";

    /** The client every statement runs through. */
    private final DatabaseClient databaseClient;

    /**
     * Creates the store.
     *
     * @param databaseClient the client every statement runs through.
     */
    public R2dbcJobStore(final DatabaseClient databaseClient) {

        this.databaseClient = Objects.requireNonNull(databaseClient, "databaseClient");
    }

    @Override
    public Flow.Publisher<Job> enqueue(
        final JobRequest request, final JobKeyPolicy keyPolicy, final JobDedupeScope dedupeScope, final Instant now) {

        final String id = UUID.randomUUID().toString();
        final String tenant = JobTenants.stored(request.tenant());
        final Mono<Long> released = R2dbcJobRows.releaseDedupe(databaseClient, request, dedupeScope);
        final DatabaseClient.GenericExecuteSpec insert
            = R2dbcJobRows.withDedupeKey(databaseClient.sql(JobStatement.INSERT.sql()), request.dedupeKey());
        final Mono<Long> inserted = insert.bind(ID, id)
            .bind(TENANT, tenant)
            .bind(KIND, request.kind())
            .bind(KEY, request.key())
            .bind("keyPolicy", keyPolicy.name())
            .bind(PAYLOAD, request.payload())
            .bind(NOW, R2dbcJobRows.utcOf(now))
            .bind(DUE_AT, R2dbcJobRows.utcOf(R2dbcJobRows.startOf(request, now)))
            .fetch()
            .rowsUpdated();
        final Mono<Long> superseded = supersedeKey(request, keyPolicy, now);
        final DatabaseClient.GenericExecuteSpec select
            = R2dbcJobRows.withDedupeKey(databaseClient.sql(JobStatement.SELECT_ENQUEUED.sql()), request.dedupeKey());
        final Mono<Job> recorded
            = select.bind(ID, id).bind(TENANT, tenant).bind(KIND, request.kind()).map(R2dbcJobRows::toJob).one();
        return ReactorFlow.toFlow(released.then(inserted).then(superseded).then(recorded));
    }

    @Override
    public Flow.Publisher<JobClaim> claim(
        final String kind, final int limit, final Instant now, final Instant leaseUntil) {

        final String token = UUID.randomUUID().toString();
        final Flux<JobClaim> claimed = databaseClient.sql(JobStatement.CLAIM.sql())
            .bind(KIND, kind)
            .bind("limit", limit)
            .bind(NOW, R2dbcJobRows.utcOf(now))
            .bind("leaseUntil", R2dbcJobRows.utcOf(leaseUntil))
            .bind(TOKEN, token)
            .map(R2dbcJobRows::toJob)
            .all()
            .map(job -> new JobClaim(job, token));
        return ReactorFlow.toFlow(claimed);
    }

    @Override
    public Flow.Publisher<Boolean> complete(final JobClaim claim, final Instant now) {

        return R2dbcJobRows.changed(claimed(JobStatement.COMPLETE.sql(), claim, now));
    }

    @Override
    public Flow.Publisher<Boolean> retryLater(
        final JobClaim claim, final Instant dueAt, final String error, final Instant now) {

        return R2dbcJobRows
            .changed(claimed(JobStatement.RETRY_LATER.sql(), claim, now).bind(DUE_AT, R2dbcJobRows.utcOf(dueAt))
                .bind(ERROR, JobFailures.fitted(error)));
    }

    @Override
    public Flow.Publisher<Boolean> giveUp(final JobClaim claim, final String error, final Instant now) {

        return R2dbcJobRows
            .changed(claimed(JobStatement.GIVE_UP.sql(), claim, now).bind(ERROR, JobFailures.fitted(error)));
    }

    @Override
    public Flow.Publisher<Job> recoverExpired(final String kind, final int maxAttempts, final Instant now) {

        return ReactorFlow.toFlow(databaseClient.sql(JobStatement.RECOVER_EXPIRED.sql())
            .bind("maxAttempts", maxAttempts)
            .bind(NOW, R2dbcJobRows.utcOf(now))
            .bind(REASON, JobReason.ABANDONED.text())
            .bind(KIND, kind)
            .map(R2dbcJobRows::toJob)
            .all());
    }

    @Override
    public Flow.Publisher<Long> supersedeWaiting(final Instant now) {

        return ReactorFlow.toFlow(databaseClient.sql(JobStatement.SUPERSEDE_WAITING.sql())
            .bind(REASON, JobReason.REPLACED.text())
            .bind(NOW, R2dbcJobRows.utcOf(now))
            .fetch()
            .rowsUpdated());
    }

    @Override
    public Flow.Publisher<Long> purgeFinished(final Instant finishedBefore) {

        return ReactorFlow.toFlow(databaseClient.sql(JobStatement.PURGE_FINISHED.sql())
            .bind("before", R2dbcJobRows.utcOf(finishedBefore))
            .fetch()
            .rowsUpdated());
    }

    @Override
    public Flow.Publisher<Job> findByKey(final @Nullable String tenant, final String kind, final String key) {

        return ReactorFlow.toFlow(databaseClient.sql(JobStatement.FIND_BY_KEY.sql())
            .bind(TENANT, JobTenants.stored(tenant))
            .bind(KIND, kind)
            .bind(KEY, key)
            .map(R2dbcJobRows::toJob)
            .all());
    }

    // An empty IN list is not valid SQL, and no key can have a job anyway.
    @Override
    public Flow.Publisher<Job> findLatestByKeys(
        final @Nullable String tenant, final String kind, final Collection<String> keys) {

        if (keys.isEmpty()) {

            return ReactorFlow.toFlow(Flux.empty());
        }

        return ReactorFlow.toFlow(databaseClient.sql(JobStatement.FIND_LATEST_BY_KEYS.sql())
            .bind(TENANT, JobTenants.stored(tenant))
            .bind(KIND, kind)
            .bind(KEYS, List.copyOf(keys))
            .map(R2dbcJobRows::toJob)
            .all());
    }

    @Override
    public Flow.Publisher<Job> find(final @Nullable String tenant, final String id) {

        return ReactorFlow.toFlow(databaseClient.sql(JobStatement.FIND.sql())
            .bind(TENANT, JobTenants.stored(tenant))
            .bind(ID, id)
            .map(R2dbcJobRows::toJob)
            .one());
    }

    @Override
    public Flow.Publisher<Job> retryFailed(final @Nullable String tenant, final String id, final Instant now) {

        return ReactorFlow.toFlow(databaseClient.sql(JobStatement.RETRY_FAILED.sql())
            .bind(TENANT, JobTenants.stored(tenant))
            .bind(NOW, R2dbcJobRows.utcOf(now))
            .bind(ID, id)
            .map(R2dbcJobRows::toJob)
            .one());
    }

    @Override
    public Flow.Publisher<Job> cancel(final @Nullable String tenant, final String id, final Instant now) {

        return ReactorFlow.toFlow(databaseClient.sql(JobStatement.CANCEL.sql())
            .bind(TENANT, JobTenants.stored(tenant))
            .bind(NOW, R2dbcJobRows.utcOf(now))
            .bind(REASON, JobReason.CANCELLED.text())
            .bind(ID, id)
            .map(R2dbcJobRows::toJob)
            .one());
    }

    private Mono<Long> supersedeKey(final JobRequest request, final JobKeyPolicy keyPolicy, final Instant now) {

        if (keyPolicy != JobKeyPolicy.REPLACE) {

            return Mono.just(0L);
        }
        return databaseClient.sql(JobStatement.SUPERSEDE_KEY.sql())
            .bind(REASON, JobReason.REPLACED.text())
            .bind(NOW, R2dbcJobRows.utcOf(now))
            .bind(TENANT, JobTenants.stored(request.tenant()))
            .bind(KIND, request.kind())
            .bind(KEY, request.key())
            .fetch()
            .rowsUpdated();
    }

    private DatabaseClient.GenericExecuteSpec claimed(final String statement, final JobClaim claim, final Instant now) {

        return databaseClient.sql(statement)
            .bind(NOW, R2dbcJobRows.utcOf(now))
            .bind(ID, claim.job().id())
            .bind(TOKEN, claim.token());
    }
}
