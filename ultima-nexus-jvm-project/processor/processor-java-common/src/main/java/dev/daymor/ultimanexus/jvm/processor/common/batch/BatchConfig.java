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

package dev.daymor.ultimanexus.jvm.processor.common.batch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Resolved per-entity batch configuration — the list of batch jobs to generate.
 *
 * <p>
 * Each batch annotation on the source entity contributes one
 * {@link BatchJobSpec}: {@code @BatchImport} / {@code @BatchExport} add file
 * jobs, {@code @BatchLoad} a database-ETL job, {@code @BatchDrain} a
 * messaging-drain job, and each {@code @BatchJob} a custom job. Returns
 * {@link #disabled()} — an empty list — when no batch annotation is present, and
 * every batch artefact emission is then skipped.
 * </p>
 *
 * {@snippet :
 * BatchConfig config = SourceBatchConfigReader.resolve(typeElement);
 *
 * if (config.enabled()) {
 *
 *     for (BatchJobSpec spec: config.jobs()) {
 *
 *         // emit the {Entity}{Kind}BatchJob and its trigger
 *     }
 * }
 * }
 *
 * @param  jobs the batch jobs to generate, in declaration order.
 * @author      Malcolm Rozé
 * @see         SourceBatchConfigReader
 * @see         BatchJobSpec
 * @since       0.9.0
 */
public record BatchConfig(List<BatchJobSpec> jobs) {

    /** The default chunk size when an annotation omits it. */
    public static final int DEFAULT_CHUNK_SIZE = 100;

    /**
     * Canonical constructor applying an order-preserving defensive copy of the
     * job list.
     *
     * @param jobs the batch jobs.
     */
    public BatchConfig {

        Objects.requireNonNull(jobs, "jobs");
        jobs = Collections.unmodifiableList(new ArrayList<>(jobs));
    }

    /**
     * Whether any batch job is configured for the entity.
     *
     * @return {@code true} when at least one job is present.
     */
    public boolean enabled() {

        return !jobs.isEmpty();
    }

    /**
     * Whether any configured job is a file job, so the generated batch
     * controller needs the file-storage port injected.
     *
     * @return {@code true} when a {@code FILE_IMPORT} or {@code FILE_EXPORT}
     *         job is present.
     */
    public boolean hasFileJob() {

        return jobs.stream()
            .anyMatch(job -> job.kind() == BatchJobKind.FILE_IMPORT || job.kind() == BatchJobKind.FILE_EXPORT);
    }

    /**
     * Returns the disabled configuration — an empty job list — used when the
     * source entity carries no batch annotation.
     *
     * @return the disabled configuration, never {@code null}.
     */
    public static BatchConfig disabled() {

        return new BatchConfig(List.of());
    }
}
