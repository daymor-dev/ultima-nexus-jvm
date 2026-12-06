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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.job.jdbc;

import java.sql.Types;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobClaim;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDedupeScope;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobFailures;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobKeyPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobStorePort;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobReason;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobStatement;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobTenants;

/**
 * Keeps background jobs in a relational table over {@link JdbcClient}.
 *
 * <p>
 * Every transition is one of the shared {@link JobStatement}, a single
 * conditional statement, so no transition reads a value in Java and writes a
 * decision based on it. Statements run through the client's data source, so
 * an enqueue made inside the caller's transaction — JDBC or JPA over the same
 * data source — commits or rolls back with the change that asked for it.
 * Instants are stored as UTC timestamps without a zone.
 * </p>
 *
 * {@snippet :
 *
 * JdbcJobStore store = new JdbcJobStore(JdbcClient.create(dataSource));
 *
 * List<JobClaim> claimed = store.claim("report.render", 4, now, now.plus(lease));
 * }
 *
 * @author Malcolm Rozé
 * @see    JobStorePort
 * @since  0.9.0
 */
public class JdbcJobStore implements JobStorePort {

    /** The bind name of the instant a job is due. */
    private static final String DUE_AT = "dueAt";

    /** The bind name of a job identifier. */
    private static final String ID = "id";

    /** The bind name of a kind. */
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

    /** The bind name of a dedupe key. */
    private static final String DEDUPE_KEY = "dedupeKey";

    /** The parameter naming the tenant a statement is confined to. */
    private static final String TENANT = "tenant";

    /** Maps a result row onto the neutral job record. */
    private static final RowMapper<Job> JOB_MAPPER = (row, rowNum) -> JdbcJobRows.toJob(row);

    /** The client every statement runs through. */
    private final JdbcClient jdbcClient;

    /**
     * Creates the store.
     *
     * @param jdbcClient the client every statement runs through.
     */
    public JdbcJobStore(final JdbcClient jdbcClient) {

        this.jdbcClient = Objects.requireNonNull(jdbcClient, "jdbcClient");
    }

    @Override
    public Job enqueue(
        final JobRequest request, final JobKeyPolicy keyPolicy, final JobDedupeScope dedupeScope, final Instant now) {

        final String id = UUID.randomUUID().toString();
        final String tenant = JobTenants.stored(request.tenant());

        if (dedupeScope == JobDedupeScope.WHILE_ACTIVE && request.dedupeKey() != null) {

            jdbcClient.sql(JobStatement.RELEASE_DEDUPE.sql())
                .param(TENANT, tenant)
                .param(KIND, request.kind())
                .param(DEDUPE_KEY, request.dedupeKey())
                .update();
        }
        jdbcClient.sql(JobStatement.INSERT.sql())
            .param(ID, id)
            .param(TENANT, tenant)
            .param(KIND, request.kind())
            .param(KEY, request.key())
            .param(DEDUPE_KEY, request.dedupeKey(), Types.VARCHAR)
            .param("keyPolicy", keyPolicy.name())
            .param(PAYLOAD, request.payload())
            .param(NOW, JdbcJobRows.utcOf(now))
            .param(DUE_AT, JdbcJobRows.utcOf(startOf(request, now)))
            .update();

        if (keyPolicy == JobKeyPolicy.REPLACE) {

            jdbcClient.sql(JobStatement.SUPERSEDE_KEY.sql())
                .param(REASON, JobReason.REPLACED.text())
                .param(NOW, JdbcJobRows.utcOf(now))
                .param(TENANT, tenant)
                .param(KIND, request.kind())
                .param(KEY, request.key())
                .update();
        }
        return jdbcClient.sql(JobStatement.SELECT_ENQUEUED.sql())
            .param(ID, id)
            .param(TENANT, tenant)
            .param(KIND, request.kind())
            .param(DEDUPE_KEY, request.dedupeKey(), Types.VARCHAR)
            .query(JOB_MAPPER)
            .single();
    }

    private static Instant startOf(final JobRequest request, final Instant now) {

        final Instant startAfter = request.startAfter();

        if (startAfter == null) {

            return now;
        }
        return startAfter;
    }

    @Override
    public List<JobClaim> claim(final String kind, final int limit, final Instant now, final Instant leaseUntil) {

        final String token = UUID.randomUUID().toString();
        return jdbcClient.sql(JobStatement.CLAIM.sql())
            .param(KIND, kind)
            .param("limit", limit)
            .param(NOW, JdbcJobRows.utcOf(now))
            .param("leaseUntil", JdbcJobRows.utcOf(leaseUntil))
            .param(TOKEN, token)
            .query(JOB_MAPPER)
            .list()
            .stream()
            .map(job -> new JobClaim(job, token))
            .toList();
    }

    @Override
    public boolean complete(final JobClaim claim, final Instant now) {

        return claimed(JobStatement.COMPLETE.sql(), claim, now).update() > 0;
    }

    @Override
    public boolean retryLater(final JobClaim claim, final Instant dueAt, final String error, final Instant now) {

        return claimed(JobStatement.RETRY_LATER.sql(), claim, now).param(DUE_AT, JdbcJobRows.utcOf(dueAt))
            .param(ERROR, JobFailures.fitted(error))
            .update()
            > 0;
    }

    @Override
    public boolean giveUp(final JobClaim claim, final String error, final Instant now) {

        return claimed(JobStatement.GIVE_UP.sql(), claim, now).param(ERROR, JobFailures.fitted(error)).update() > 0;
    }

    @Override
    public List<Job> recoverExpired(final String kind, final int maxAttempts, final Instant now) {

        return jdbcClient.sql(JobStatement.RECOVER_EXPIRED.sql())
            .param("maxAttempts", maxAttempts)
            .param(NOW, JdbcJobRows.utcOf(now))
            .param(REASON, JobReason.ABANDONED.text())
            .param(KIND, kind)
            .query(JOB_MAPPER)
            .list();
    }

    @Override
    public long supersedeWaiting(final Instant now) {

        return jdbcClient.sql(JobStatement.SUPERSEDE_WAITING.sql())
            .param(REASON, JobReason.REPLACED.text())
            .param(NOW, JdbcJobRows.utcOf(now))
            .update();
    }

    @Override
    public long purgeFinished(final Instant finishedBefore) {

        return jdbcClient.sql(JobStatement.PURGE_FINISHED.sql())
            .param("before", JdbcJobRows.utcOf(finishedBefore))
            .update();
    }

    @Override
    public List<Job> findByKey(final @Nullable String tenant, final String kind, final String key) {

        return jdbcClient.sql(JobStatement.FIND_BY_KEY.sql())
            .param(TENANT, JobTenants.stored(tenant))
            .param(KIND, kind)
            .param(KEY, key)
            .query(JOB_MAPPER)
            .list();
    }

    // An empty IN list is not valid SQL, and no key can have a job anyway.
    @Override
    public List<Job> findLatestByKeys(final @Nullable String tenant, final String kind, final Collection<String> keys) {

        if (keys.isEmpty()) {

            return List.of();
        }

        return jdbcClient.sql(JobStatement.FIND_LATEST_BY_KEYS.sql())
            .param(TENANT, JobTenants.stored(tenant))
            .param(KIND, kind)
            .param(KEYS, List.copyOf(keys))
            .query(JOB_MAPPER)
            .list();
    }

    @Override
    public Optional<Job> find(final @Nullable String tenant, final String id) {

        return jdbcClient.sql(JobStatement.FIND.sql())
            .param(TENANT, JobTenants.stored(tenant))
            .param(ID, id)
            .query(JOB_MAPPER)
            .optional();
    }

    @Override
    public Optional<Job> retryFailed(final @Nullable String tenant, final String id, final Instant now) {

        return jdbcClient.sql(JobStatement.RETRY_FAILED.sql())
            .param(TENANT, JobTenants.stored(tenant))
            .param(NOW, JdbcJobRows.utcOf(now))
            .param(ID, id)
            .query(JOB_MAPPER)
            .optional();
    }

    @Override
    public Optional<Job> cancel(final @Nullable String tenant, final String id, final Instant now) {

        return jdbcClient.sql(JobStatement.CANCEL.sql())
            .param(TENANT, JobTenants.stored(tenant))
            .param(NOW, JdbcJobRows.utcOf(now))
            .param(REASON, JobReason.CANCELLED.text())
            .param(ID, id)
            .query(JOB_MAPPER)
            .optional();
    }

    private JdbcClient.StatementSpec claimed(final String statement, final JobClaim claim, final Instant now) {

        return jdbcClient.sql(statement)
            .param(NOW, JdbcJobRows.utcOf(now))
            .param(ID, claim.job().id())
            .param(TOKEN, claim.token());
    }
}
