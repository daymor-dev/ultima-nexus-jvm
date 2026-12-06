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

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Flow;

import org.springframework.r2dbc.core.DatabaseClient;

import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobStatsPort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobStatement;

/**
 * Counts the background jobs per state over {@link DatabaseClient}, with one grouped statement.
 *
 * {@snippet :
 *
 * Flow.Publisher<Map<JobState, Long>> counts = new R2dbcJobStats(databaseClient).countByState();
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveJobStatsPort
 * @since  0.9.0
 */
public class R2dbcJobStats implements ReactiveJobStatsPort {

    /** The column holding the state. */
    private static final String STATE = "state";

    /** The column holding the count. */
    private static final String TOTAL = "total";

    /** The client the statement runs through. */
    private final DatabaseClient databaseClient;

    /**
     * Creates the statistics.
     *
     * @param databaseClient the client the statement runs through.
     */
    public R2dbcJobStats(final DatabaseClient databaseClient) {

        this.databaseClient = Objects.requireNonNull(databaseClient, "databaseClient");
    }

    @Override
    public Flow.Publisher<Map<JobState, Long>> countByState() {

        return ReactorFlow.toFlow(databaseClient.sql(JobStatement.COUNT_BY_STATE.sql())
            .map(row -> Map.entry(JobState.valueOf(Objects.requireNonNull(row.get(STATE, String.class), STATE)),
                Objects.requireNonNull(row.get(TOTAL, Long.class), TOTAL)))
            .all()
            .collect(() -> new EnumMap<JobState, Long>(JobState.class),
                (counts, entry) -> counts.put(entry.getKey(), entry.getValue()))
            .map(Map::copyOf));
    }
}
