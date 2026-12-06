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

import java.util.Objects;
import java.util.UUID;

/**
 * The outcome of a completed batch job run.
 *
 * <p>
 * Carries the {@code jobId} the run was tracked under, the terminal
 * {@code status} the batch engine reported (for example {@code COMPLETED} or
 * {@code FAILED}), and the {@code readCount} / {@code writeCount} the engine
 * counted. Returned by {@link BatchJobPort#run} and, when a run is dispatched
 * asynchronously, surfaced as the tracked job's result so a client polling the
 * job resource sees the counts once the run finishes.
 * </p>
 *
 * {@snippet :
 *
 * BatchJobResult result = batchJobPort.run(request);
 *
 * long imported = result.writeCount();
 * }
 *
 * @param  jobId      the identifier the run was tracked under.
 * @param  status     the terminal status the engine reported.
 * @param  readCount  the number of records read.
 * @param  writeCount the number of records written.
 * @author            Malcolm Rozé
 * @see               BatchJobPort
 * @since             0.9.0
 */
public record BatchJobResult(UUID jobId, String status, long readCount, long writeCount) {

    /**
     * Canonical constructor enforcing non-null components.
     *
     * @param jobId      the run identifier.
     * @param status     the terminal status.
     * @param readCount  the records read.
     * @param writeCount the records written.
     */
    public BatchJobResult {

        Objects.requireNonNull(jobId, "jobId");
        Objects.requireNonNull(status, "status");
    }
}
