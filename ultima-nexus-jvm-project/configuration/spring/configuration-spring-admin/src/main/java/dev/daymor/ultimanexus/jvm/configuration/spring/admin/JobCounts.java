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

import java.util.Map;

/**
 * The background jobs of the queue by state.
 *
 * @param  counts the number of jobs in each state; every state is present, zero when it holds no job.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
public record JobCounts(Map<String, Long> counts) {

    /** Keeps the counts as given, immutable. */
    public JobCounts {

        counts = Map.copyOf(counts);
    }
}
