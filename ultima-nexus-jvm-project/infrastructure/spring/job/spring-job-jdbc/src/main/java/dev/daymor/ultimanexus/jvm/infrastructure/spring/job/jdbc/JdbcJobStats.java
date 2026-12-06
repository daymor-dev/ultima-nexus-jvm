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

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

import org.springframework.jdbc.core.simple.JdbcClient;

import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobStatsPort;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobStatement;

/**
 * Counts the background jobs per state over {@link JdbcClient}, with one grouped statement.
 *
 * {@snippet :
 *
 * Map<JobState, Long> counts = new JdbcJobStats(JdbcClient.create(dataSource)).countByState();
 * }
 *
 * @author Malcolm Rozé
 * @see    JobStatsPort
 * @since  0.9.0
 */
public class JdbcJobStats implements JobStatsPort {

    /** The client the statement runs through. */
    private final JdbcClient jdbcClient;

    /**
     * Creates the statistics.
     *
     * @param jdbcClient the client the statement runs through.
     */
    public JdbcJobStats(final JdbcClient jdbcClient) {

        this.jdbcClient = Objects.requireNonNull(jdbcClient, "jdbcClient");
    }

    @Override
    public Map<JobState, Long> countByState() {

        final Map<JobState, Long> counts = new EnumMap<>(JobState.class);

        jdbcClient.sql(JobStatement.COUNT_BY_STATE.sql()).query(row -> {

            counts.put(JobState.valueOf(row.getString("state")), row.getLong("total"));
        });
        return Map.copyOf(counts);
    }
}
