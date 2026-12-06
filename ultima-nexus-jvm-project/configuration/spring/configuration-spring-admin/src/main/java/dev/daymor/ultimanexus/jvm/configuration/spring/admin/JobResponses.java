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

package dev.daymor.ultimanexus.jvm.configuration.spring.admin;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;

/**
 * Maps the job counts of the queue to the response, once for both stacks.
 *
 * <p>
 * Kept apart from {@link AdminResponses} so the schedule routes never load the job contract.
 * </p>
 *
 * {@snippet :
 *
 * ResponseEntity<Object> response = JobResponses.of(store.countByState());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class JobResponses {

    private JobResponses() {

        // Not instantiable
    }

    /**
     * The job counts with every state present.
     *
     * @param  counts the counts the statistics answered.
     * @return        the {@code 200} response.
     */
    static ResponseEntity<Object> of(final Map<JobState, Long> counts) {

        final Map<String, Long> all = new LinkedHashMap<>();

        for (final JobState state: JobState.values()) {

            all.put(state.name(), counts.getOrDefault(state, 0L));
        }
        return ResponseEntity.ok(new JobCounts(all));
    }
}
