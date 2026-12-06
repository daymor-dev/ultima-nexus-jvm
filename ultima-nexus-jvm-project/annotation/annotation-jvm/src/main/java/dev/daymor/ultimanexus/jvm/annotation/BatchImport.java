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
 * Opt-in bulk file import for a generated CRUD entity.
 *
 * <p>
 * Presence of {@code @BatchImport} on the spec record (or class) wires the
 * generated stack with a Spring Batch job that reads a whole file of records
 * and saves each one, plus a trigger endpoint —
 * {@code POST /{path}/batch/import} — that accepts a multipart upload, stores
 * it through the framework's {@code FileStoragePort}, and launches the job
 * asynchronously. The endpoint answers {@code 202 Accepted} with a
 * {@code Location} header pointing at the job-status resource the caller polls
 * for the read / write counts, reusing the framework's async job store.
 * </p>
 *
 * <p>
 * The job maps the file to the entity's generated request record — a delimited
 * flat file for {@link BatchFormat#CSV} (the default) or a JSON array for
 * {@link BatchFormat#JSON} — and drives the entity's save use case, so an
 * import obeys the same validation and persistence path as a single
 * {@code POST}. The chunk size bounds the transaction and restart granularity.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @BatchImport(format = BatchFormat.CSV, chunkSize = 500)
 * public record Customer(@Nullable UUID id, String name, String email) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    BatchExport
 * @see    BatchFormat
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface BatchImport {

    /**
     * The format the uploaded file is read in.
     *
     * @return the import file format; defaults to {@link BatchFormat#CSV}
     */
    BatchFormat format() default BatchFormat.CSV;

    /**
     * The chunk size — the number of records read, processed, and written in
     * one transaction before the next chunk starts.
     *
     * <p>
     * A larger chunk trades restart granularity for throughput. Restarting a
     * failed import resumes at the last committed chunk boundary.
     * </p>
     *
     * @return the chunk size; defaults to {@code 100}
     */
    int chunkSize() default 100;
}
