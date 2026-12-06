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
import java.util.List;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.annotation.BatchFormat;
import dev.daymor.ultimanexus.jvm.annotation.BatchSource;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reads the batch annotations off a language-neutral declaration into a
 * {@link BatchConfig}.
 *
 * <p>
 * Reads {@code @BatchImport}, {@code @BatchExport}, {@code @BatchLoad},
 * {@code @BatchDrain}, and each {@code @BatchJob} (directly or through the
 * synthesised {@code @BatchJobs} container), producing one {@link BatchJobSpec}
 * per declaration. Returns {@link BatchConfig#disabled()} when none is present.
 * Unknown attributes are tolerated for forward compatibility.
 * </p>
 *
 * {@snippet :
 *
 * BatchConfig config = SourceBatchConfigReader.read(sourceType);
 *
 * for (BatchJobSpec spec: config.jobs()) {
 *
 *     // emit the job for spec.kind()
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    BatchConfig
 * @since  0.9.0
 */
public final class SourceBatchConfigReader {

    /** The {@code @BatchImport} annotation FQN. */
    private static final String IMPORT_FQN = "dev.daymor.ultimanexus.jvm.annotation.BatchImport";

    /** The {@code @BatchExport} annotation FQN. */
    private static final String EXPORT_FQN = "dev.daymor.ultimanexus.jvm.annotation.BatchExport";

    /** The {@code @BatchLoad} annotation FQN. */
    private static final String LOAD_FQN = "dev.daymor.ultimanexus.jvm.annotation.BatchLoad";

    /** The {@code @BatchDrain} annotation FQN. */
    private static final String DRAIN_FQN = "dev.daymor.ultimanexus.jvm.annotation.BatchDrain";

    /** The {@code @BatchJob} annotation FQN. */
    private static final String JOB_FQN = "dev.daymor.ultimanexus.jvm.annotation.BatchJob";

    /** The {@code @BatchJobs} container annotation FQN. */
    private static final String JOBS_FQN = "dev.daymor.ultimanexus.jvm.annotation.BatchJobs";

    /** The {@code format} attribute name. */
    private static final String FORMAT_ATTR = "format";

    /** The {@code chunkSize} attribute name. */
    private static final String CHUNK_SIZE_ATTR = "chunkSize";

    /** The {@code query} attribute name. */
    private static final String QUERY_ATTR = "query";

    /** The {@code sortKey} attribute name. */
    private static final String SORT_KEY_ATTR = "sortKey";

    /** The {@code source} attribute name. */
    private static final String SOURCE_ATTR = "source";

    /** The {@code destination} attribute name. */
    private static final String DESTINATION_ATTR = "destination";

    /** The {@code name} attribute name. */
    private static final String NAME_ATTR = "name";

    /** The {@code reader} attribute name. */
    private static final String READER_ATTR = "reader";

    /** The {@code writer} attribute name. */
    private static final String WRITER_ATTR = "writer";

    /** The {@code processor} attribute name. */
    private static final String PROCESSOR_ATTR = "processor";

    /** The {@code value} attribute name of the container annotation. */
    private static final String VALUE_ATTR = "value";

    /** The sort key a load job pages by when {@code @BatchLoad} names none. */
    private static final String DEFAULT_SORT_KEY = "id";

    /** The job-name suffix identifying a file-import job. */
    private static final String IMPORT_SUFFIX = "Import";

    /** The job-name suffix identifying a file-export job. */
    private static final String EXPORT_SUFFIX = "Export";

    /** The job-name suffix identifying a database-load job. */
    private static final String LOAD_SUFFIX = "Load";

    /** The job-name suffix identifying a queue-drain job. */
    private static final String DRAIN_SUFFIX = "Drain";

    private SourceBatchConfigReader() {

        // Not instantiable
    }

    /**
     * Reads the batch configuration from a language-neutral declaration.
     *
     * {@snippet :
     *
     * BatchConfig config = SourceBatchConfigReader.read(sourceType);
     * }
     *
     * @param  sourceType the annotated declaration.
     * @return            the resolved {@link BatchConfig} — never {@code null}.
     */
    public static BatchConfig read(final SourceType sourceType) {

        final String entity = sourceType.className().simpleName();
        final List<BatchJobSpec> jobs = new ArrayList<>();

        sourceType.annotation(IMPORT_FQN)
            .ifPresent(annotation -> jobs.add(fileJob(annotation, BatchJobKind.FILE_IMPORT, entity + IMPORT_SUFFIX)));
        sourceType.annotation(EXPORT_FQN)
            .ifPresent(annotation -> jobs.add(fileJob(annotation, BatchJobKind.FILE_EXPORT, entity + EXPORT_SUFFIX)));
        sourceType.annotation(LOAD_FQN).ifPresent(annotation -> jobs.add(loadJob(annotation, entity + LOAD_SUFFIX)));
        sourceType.annotation(DRAIN_FQN).ifPresent(annotation -> jobs.add(drainJob(annotation, entity + DRAIN_SUFFIX)));
        addCustomJobs(jobs, sourceType);

        if (jobs.isEmpty()) {

            return BatchConfig.disabled();
        }
        return new BatchConfig(jobs);
    }

    private static BatchJobSpec fileJob(final SourceAnnotation annotation, final BatchJobKind kind, final String name) {

        return BatchJobSpec.file(kind, name, format(annotation), chunkSize(annotation));
    }

    private static BatchJobSpec loadJob(final SourceAnnotation annotation, final String name) {

        return BatchJobSpec.dbLoad(name, annotation.stringValue(QUERY_ATTR).orElse(""),
            annotation.stringValue(SORT_KEY_ATTR).filter(key -> !key.isBlank()).orElse(DEFAULT_SORT_KEY),
            chunkSize(annotation));
    }

    private static BatchJobSpec drainJob(final SourceAnnotation annotation, final String name) {

        return BatchJobSpec.drain(name, source(annotation), annotation.stringValue(DESTINATION_ATTR).orElse(""),
            chunkSize(annotation));
    }

    private static void addCustomJobs(final List<BatchJobSpec> jobs, final SourceType sourceType) {

        final Optional<SourceAnnotation> container = sourceType.annotation(JOBS_FQN);

        if (container.isPresent()) {

            for (final SourceAnnotation entry: container.get().annotationArrayValue(VALUE_ATTR)) {

                jobs.add(customJob(entry));
            }
            return;
        }
        sourceType.annotation(JOB_FQN).ifPresent(single -> jobs.add(customJob(single)));
    }

    private static BatchJobSpec customJob(final SourceAnnotation annotation) {

        return BatchJobSpec.custom(annotation.stringValue(NAME_ATTR).orElse(""),
            annotation.stringValue(READER_ATTR).orElse(""), annotation.stringValue(WRITER_ATTR).orElse(""),
            annotation.stringValue(PROCESSOR_ATTR).orElse(""), chunkSize(annotation));
    }

    private static BatchFormat format(final SourceAnnotation annotation) {

        return annotation.enumValue(FORMAT_ATTR).map(BatchFormat::valueOf).orElse(BatchFormat.CSV);
    }

    private static BatchSource source(final SourceAnnotation annotation) {

        return annotation.enumValue(SOURCE_ATTR).map(BatchSource::valueOf).orElse(BatchSource.KAFKA);
    }

    private static int chunkSize(final SourceAnnotation annotation) {

        return annotation.intValue(CHUNK_SIZE_ATTR).orElse(BatchConfig.DEFAULT_CHUNK_SIZE);
    }
}
