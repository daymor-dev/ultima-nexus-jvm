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
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.concurrent.Flow;

import io.r2dbc.spi.Readable;
import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDedupeScope;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobStatement;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobTenants;

/**
 * Converts between the reactive job store's rows and binds and the neutral
 * job record.
 *
 * <p>
 * Instants are stored as timestamps without a zone and read back as UTC, the
 * zone every instant is written in.
 * </p>
 *
 * {@snippet :
 *
 * databaseClient.sql(JobStatement.FIND.sql()).bind("id", id).map(R2dbcJobRows::toJob).one();
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcJobStore
 * @since  0.9.0
 */
final class R2dbcJobRows {

    /** The column and bind name of a kind. */
    private static final String KIND = "kind";

    /** The bind name of a dedupe key. */
    private static final String DEDUPE_KEY = "dedupeKey";

    private R2dbcJobRows() {

        // Not instantiable
    }

    static LocalDateTime utcOf(final Instant instant) {

        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    // R2DBC rejects a plain null bind, so an absent dedupe key is bound as a typed null.
    static DatabaseClient.GenericExecuteSpec withDedupeKey(
        final DatabaseClient.GenericExecuteSpec statement, final @Nullable String dedupeKey) {

        if (dedupeKey == null) {

            return statement.bindNull(DEDUPE_KEY, String.class);
        }
        return statement.bind(DEDUPE_KEY, dedupeKey);
    }

    static Mono<Long> releaseDedupe(
        final DatabaseClient databaseClient, final JobRequest request, final JobDedupeScope dedupeScope) {

        if (dedupeScope != JobDedupeScope.WHILE_ACTIVE || request.dedupeKey() == null) {

            return Mono.just(0L);
        }
        return databaseClient.sql(JobStatement.RELEASE_DEDUPE.sql())
            .bind("tenant", JobTenants.stored(request.tenant()))
            .bind(KIND, request.kind())
            .bind(DEDUPE_KEY, request.dedupeKey())
            .fetch()
            .rowsUpdated();
    }

    static Instant startOf(final JobRequest request, final Instant now) {

        final Instant startAfter = request.startAfter();

        if (startAfter == null) {

            return now;
        }
        return startAfter;
    }

    static Flow.Publisher<Boolean> changed(final DatabaseClient.GenericExecuteSpec statement) {

        return ReactorFlow.toFlow(statement.fetch().rowsUpdated().map(updated -> updated > 0));
    }

    static Job toJob(final Readable row) {

        final JobRequest request = new JobRequest(required(row, KIND, String.class),
            required(row, "job_key", String.class), row.get("dedupe_key", String.class),
            required(row, "payload", String.class), null, JobTenants.normalized(row.get("tenant_id", String.class)));
        return new Job(required(row, "id", String.class), request,
            JobState.valueOf(required(row, "state", String.class)), required(row, "attempts", Integer.class),
            row.get("last_error", String.class), instantOf(row, "due_at"), instantOf(row, "enqueued_at"));
    }

    private static <T> T required(final Readable row, final String column, final Class<T> type) {

        return Objects.requireNonNull(row.get(column, type), column);
    }

    private static Instant instantOf(final Readable row, final String column) {

        return required(row, column, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }
}
