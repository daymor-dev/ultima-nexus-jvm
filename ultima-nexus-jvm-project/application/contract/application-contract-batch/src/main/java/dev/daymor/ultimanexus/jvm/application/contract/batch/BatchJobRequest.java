/*
 * Copyright (C) 2025 daymor.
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

package dev.daymor.ultimanexus.jvm.application.contract.batch;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * A vendor-neutral, source-agnostic request to run a batch job.
 *
 * <p>
 * Names the {@code jobName} the active batch engine registered and carries the
 * {@code parameters} the job needs to run. The request says nothing about where
 * data comes from or goes to — a file, a source database, a message topic, or a
 * custom reader are all launched through the same port. The job itself defines
 * its reader and writer; any location a job needs (a storage key, a source
 * query bind value, a topic offset) travels as an engine-neutral entry in
 * {@code parameters}. The map is defensively copied and keeps insertion order so
 * a job that derives a deterministic parameter signature stays stable across
 * runs.
 * </p>
 *
 * {@snippet :
 *
 * BatchJobRequest request = BatchJobRequest.of("customerImport", Map.of("storageKey", key));
 *
 * UUID jobId = batchJobPort.run(request).jobId();
 * }
 *
 * @param  jobName    the registered job name.
 * @param  parameters the engine-neutral job parameters, order-preserving and
 *                    immutable.
 * @author            Malcolm Rozé
 * @see               BatchJobPort
 * @since             0.9.0
 */
public record BatchJobRequest(String jobName, Map<String, String> parameters) {

    /**
     * Canonical constructor enforcing non-null components and an
     * order-preserving immutable parameter map.
     *
     * @param jobName    the registered job name.
     * @param parameters the job parameters.
     */
    public BatchJobRequest {

        Objects.requireNonNull(jobName, "jobName");
        Objects.requireNonNull(parameters, "parameters");
        parameters = Collections.unmodifiableMap(new LinkedHashMap<>(parameters));
    }

    /**
     * Creates a request with no additional parameters.
     *
     * @param  jobName the registered job name.
     * @return         the request.
     */
    public static BatchJobRequest of(final String jobName) {

        return new BatchJobRequest(jobName, Map.of());
    }

    /**
     * Creates a request carrying the given parameters.
     *
     * @param  jobName    the registered job name.
     * @param  parameters the job parameters.
     * @return            the request.
     */
    public static BatchJobRequest of(final String jobName, final Map<String, String> parameters) {

        return new BatchJobRequest(jobName, parameters);
    }
}
