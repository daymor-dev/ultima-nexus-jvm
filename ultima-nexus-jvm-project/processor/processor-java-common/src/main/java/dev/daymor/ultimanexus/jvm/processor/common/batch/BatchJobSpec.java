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

import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.BatchFormat;
import dev.daymor.ultimanexus.jvm.annotation.BatchSource;

/**
 * A single resolved batch job to generate for an entity.
 *
 * <p>
 * One {@link BatchConfig} carries a list of these — a {@code @BatchImport}
 * contributes a {@link BatchJobKind#FILE_IMPORT} spec, a {@code @BatchLoad} a
 * {@link BatchJobKind#DB_LOAD} spec, and so on. Only the fields relevant to the
 * {@link #kind()} are populated; the rest carry their neutral defaults. The
 * {@link #name()} is the job name that forms the trigger sub-path and the
 * registered Spring Batch job bean name.
 * </p>
 *
 * @param  kind          the job kind the coordinator switches on.
 * @param  name          the job name (trigger sub-path + job bean name).
 * @param  chunkSize     the chunk size for the generated step.
 * @param  format        the file format for {@code FILE_*} kinds; ignored
 *                       otherwise.
 * @param  query         the source SQL query for {@code DB_LOAD}; empty
 *                       otherwise.
 * @param  sortKey       the paging sort-key column for {@code DB_LOAD}; empty
 *                       otherwise.
 * @param  source        the message broker for {@code MSG_DRAIN}; {@code null}
 *                       otherwise.
 * @param  destination   the topic / queue for {@code MSG_DRAIN}; empty
 *                       otherwise.
 * @param  readerBean    the reader bean name for {@code CUSTOM}; empty
 *                       otherwise.
 * @param  writerBean    the writer bean name for {@code CUSTOM}; empty
 *                       otherwise.
 * @param  processorBean the optional processor bean name for {@code CUSTOM};
 *                       empty otherwise.
 * @author               Malcolm Rozé
 * @see                  BatchConfig
 * @see                  BatchJobKind
 * @since                0.9.0
 */
@SuppressWarnings("checkstyle:RecordComponentNumber")
public record BatchJobSpec(
    BatchJobKind kind, String name, int chunkSize, BatchFormat format, String query, String sortKey,
    @Nullable BatchSource source, String destination, String readerBean, String writerBean, String processorBean) {

    /**
     * Canonical constructor enforcing non-null required components.
     *
     * @param kind          the job kind.
     * @param name          the job name.
     * @param chunkSize     the chunk size.
     * @param format        the file format.
     * @param query         the source SQL query.
     * @param sortKey       the paging sort key.
     * @param source        the message broker, or {@code null}.
     * @param destination   the topic / queue.
     * @param readerBean    the reader bean name.
     * @param writerBean    the writer bean name.
     * @param processorBean the processor bean name.
     */
    public BatchJobSpec {

        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(format, "format");
        Objects.requireNonNull(query, "query");
        Objects.requireNonNull(sortKey, "sortKey");
        Objects.requireNonNull(destination, "destination");
        Objects.requireNonNull(readerBean, "readerBean");
        Objects.requireNonNull(writerBean, "writerBean");
        Objects.requireNonNull(processorBean, "processorBean");
    }

    /**
     * Creates a file-import / file-export spec.
     *
     * @param  kind      the file kind ({@code FILE_IMPORT} / {@code FILE_EXPORT}).
     * @param  name      the job name.
     * @param  format    the file format.
     * @param  chunkSize the chunk size.
     * @return           the file spec.
     */
    public static
        BatchJobSpec file(final BatchJobKind kind, final String name, final BatchFormat format, final int chunkSize) {

        return new BatchJobSpec(kind, name, chunkSize, format, "", "", null, "", "", "", "");
    }

    /**
     * Creates a database-load spec.
     *
     * @param  name      the job name.
     * @param  query     the source SQL query.
     * @param  sortKey   the paging sort key.
     * @param  chunkSize the chunk size.
     * @return           the DB-load spec.
     */
    public static
        BatchJobSpec dbLoad(final String name, final String query, final String sortKey, final int chunkSize) {

        return new BatchJobSpec(BatchJobKind.DB_LOAD, name, chunkSize, BatchFormat.CSV, query, sortKey, null, "", "",
            "", "");
    }

    /**
     * Creates a messaging-drain spec.
     *
     * @param  name        the job name.
     * @param  source      the message broker.
     * @param  destination the topic / queue.
     * @param  chunkSize   the chunk size.
     * @return             the drain spec.
     */
    public static
        BatchJobSpec drain(final String name, final BatchSource source, final String destination, final int chunkSize) {

        return new BatchJobSpec(BatchJobKind.MSG_DRAIN, name, chunkSize, BatchFormat.CSV, "", "", source, destination,
            "", "", "");
    }

    /**
     * Creates a custom-job spec.
     *
     * @param  name          the job name.
     * @param  readerBean    the reader bean name.
     * @param  writerBean    the writer bean name.
     * @param  processorBean the optional processor bean name.
     * @param  chunkSize     the chunk size.
     * @return               the custom spec.
     */
    @SuppressWarnings("PMD.UseObjectForClearerAPI")
    public static BatchJobSpec custom(
        final String name, final String readerBean, final String writerBean, final String processorBean,
        final int chunkSize) {

        return new BatchJobSpec(BatchJobKind.CUSTOM, name, chunkSize, BatchFormat.CSV, "", "", null, "", readerBean,
            writerBean, processorBean);
    }
}
