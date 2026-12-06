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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Opt-in bulk file export for a generated CRUD entity.
 *
 * <p>
 * Presence of {@code @BatchExport} on the spec record (or class) wires the
 * generated stack with a Spring Batch job that reads every record of the
 * entity and writes them to a file, plus a trigger endpoint —
 * {@code POST /{path}/batch/export} — that launches the job asynchronously and
 * answers {@code 202 Accepted} with a {@code Location} header pointing at the
 * job-status resource. The written file is stored through the framework's
 * {@code FileStoragePort}, and the completed job's result carries the storage
 * key so the caller can download it.
 * </p>
 *
 * <p>
 * The job maps the entity's generated response record to the chosen format — a
 * delimited flat file for {@link BatchFormat#CSV} (the default) or a JSON array
 * for {@link BatchFormat#JSON} — reading the datastore in chunks so a large
 * export never materializes fully in the heap.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @BatchExport(format = BatchFormat.JSON, chunkSize = 500)
 * public record Customer(@Nullable UUID id, String name, String email) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    BatchImport
 * @see    BatchFormat
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface BatchExport {

    /**
     * The format the exported file is written in.
     *
     * @return the export file format; defaults to {@link BatchFormat#CSV}
     */
    BatchFormat format() default BatchFormat.CSV;

    /**
     * The chunk size — the number of records read from the datastore and
     * written in one transaction before the next chunk starts.
     *
     * @return the chunk size; defaults to {@code 100}
     */
    int chunkSize() default 100;
}
