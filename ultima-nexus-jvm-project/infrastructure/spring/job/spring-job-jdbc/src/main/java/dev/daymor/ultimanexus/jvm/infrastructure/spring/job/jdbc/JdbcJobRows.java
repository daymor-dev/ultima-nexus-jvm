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

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobTenants;

/**
 * Converts between the relational job store's rows and the neutral job
 * record.
 *
 * <p>
 * Instants are stored as timestamps without a zone and read back as UTC, the
 * zone every instant is written in.
 * </p>
 *
 * {@snippet :
 *
 * Job job = JdbcJobRows.toJob(resultSet);
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcJobStore
 * @since  0.9.0
 */
final class JdbcJobRows {

    private JdbcJobRows() {

        // Not instantiable
    }

    static LocalDateTime utcOf(final Instant instant) {

        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    static Job toJob(final ResultSet row) throws SQLException {

        final @Nullable String dedupeKey = row.getString("dedupe_key");
        final JobRequest request = new JobRequest(row.getString("kind"), row.getString("job_key"), dedupeKey,
            row.getString("payload"), null, JobTenants.normalized(row.getString("tenant_id")));
        return new Job(row.getString("id"), request, JobState.valueOf(row.getString("state")), row.getInt("attempts"),
            row.getString("last_error"), instantOf(row, "due_at"), instantOf(row, "enqueued_at"));
    }

    private static Instant instantOf(final ResultSet row, final String column) throws SQLException {

        return Objects.requireNonNull(row.getObject(column, LocalDateTime.class), column).toInstant(ZoneOffset.UTC);
    }
}
