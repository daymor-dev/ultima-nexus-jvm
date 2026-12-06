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

import java.util.Map;

/**
 * Reads how many background jobs are in each state, for an operator's queue view.
 *
 * <p>
 * A read-only peer of {@link JobStorePort}, kept apart so the store's transitions stay the only thing a backend
 * must implement to run jobs, and a backend adds the statistics only when it can answer them cheaply.
 * </p>
 *
 * {@snippet :
 *
 * Map<JobState, Long> counts = stats.countByState();
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveJobStatsPort
 * @since  0.9.0
 */
public interface JobStatsPort {

    /**
     * Counts the jobs in each state, in one statement.
     *
     * <p>
     * A state with no job has no entry.
     * </p>
     *
     * {@snippet :
     *
     * long failed = stats.countByState().getOrDefault(JobState.FAILED, 0L);
     * }
     *
     * @return the number of jobs per state, an empty map for an empty queue.
     */
    Map<JobState, Long> countByState();
}
