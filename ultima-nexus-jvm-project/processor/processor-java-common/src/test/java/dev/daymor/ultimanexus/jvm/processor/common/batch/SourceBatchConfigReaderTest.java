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

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BatchFormat;
import dev.daymor.ultimanexus.jvm.annotation.BatchSource;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the neutral batch-configuration reader against each batch
 * annotation and their combinations.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SourceBatchConfigReaderTest {

    /** The annotation package every batch annotation lives in. */
    private static final String ANNOTATION_PACKAGE = "dev.daymor.ultimanexus.jvm.annotation.";

    /** The qualified name of the type the probes annotate. */
    private static final String CUSTOMER_FQN = "com.example.Customer";

    /** The import annotation's simple name. */
    private static final String BATCH_IMPORT = "BatchImport";

    /** The load annotation's simple name. */
    private static final String BATCH_LOAD = "BatchLoad";

    /** A sort key naming a source column other than the identifier. */
    private static final String LEGACY_SORT_KEY = "legacy_id";

    /** The {@code query} attribute name. */
    private static final String QUERY_ATTR = "query";

    /** The identifier field name the probes declare. */
    private static final String ID_FIELD = "id";

    /** The {@code format} attribute name. */
    private static final String FORMAT_ATTR = "format";

    /** The {@code chunkSize} attribute name. */
    private static final String CHUNK_SIZE_ATTR = "chunkSize";

    /** A sample chunk size. */
    private static final int CHUNK = 500;

    /** A sample source query the database-load job reads from. */
    private static final String LOAD_QUERY = "SELECT * FROM legacy";

    /** A sample messaging destination the drain job reads from. */
    private static final String DRAIN_DESTINATION = "orders";

    /** A sample custom-job name. */
    private static final String CUSTOM_JOB_NAME = "reindex";

    /** A sample custom reader-bean name. */
    private static final String READER_BEAN = "orderReader";

    /** A sample custom writer-bean name. */
    private static final String WRITER_BEAN = "orderWriter";

    private static FakeSourceType customer(final FakeSourceAnnotation... annotations) {

        FakeSourceType type = FakeSourceType.of(CUSTOMER_FQN, SourceShape.RECORD, List.of(ID_FIELD), List.of());

        for (final FakeSourceAnnotation annotation: annotations) {

            type = type.withAnnotation(annotation);
        }
        return type;
    }

    private static FakeSourceAnnotation batch(final String simpleName) {

        return FakeSourceAnnotation.of(ANNOTATION_PACKAGE + simpleName);
    }

    @Test
    @DisplayName("Should report disabled when no batch annotation is present")
    void shouldReportDisabledWhenNoBatchAnnotationPresent() {

        // Act
        final BatchConfig config = SourceBatchConfigReader.read(customer());

        // Assert
        assertThat(config.enabled()).isFalse();
        assertThat(config.jobs()).isEmpty();
    }

    @Test
    @DisplayName("Should resolve a file-import job when the import annotation is present")
    void shouldResolveFileImportJobWhenImportPresent() {

        // Arrange
        final FakeSourceAnnotation annotation
            = batch(BATCH_IMPORT).with(FORMAT_ATTR, BatchFormat.JSON.name()).with(CHUNK_SIZE_ATTR, CHUNK);

        // Act
        final BatchConfig config = SourceBatchConfigReader.read(customer(annotation));

        // Assert
        assertThat(config.jobs()).singleElement().satisfies(job -> {

            assertThat(job.kind()).isEqualTo(BatchJobKind.FILE_IMPORT);
            assertThat(job.name()).isEqualTo("CustomerImport");
            assertThat(job.format()).isEqualTo(BatchFormat.JSON);
            assertThat(job.chunkSize()).isEqualTo(CHUNK);
        });
        assertThat(config.hasFileJob()).isTrue();
    }

    @Test
    @DisplayName("Should resolve import and export independently when both are present")
    void shouldResolveImportAndExportIndependentlyWhenBothPresent() {

        // Arrange
        final FakeSourceAnnotation importAnnotation = batch(BATCH_IMPORT).with(FORMAT_ATTR, BatchFormat.CSV.name());
        final FakeSourceAnnotation exportAnnotation = batch("BatchExport").with(FORMAT_ATTR, BatchFormat.JSON.name());

        // Act
        final BatchConfig config = SourceBatchConfigReader.read(customer(importAnnotation, exportAnnotation));

        // Assert
        assertThat(config.jobs()).extracting(BatchJobSpec::kind)
            .containsExactly(BatchJobKind.FILE_IMPORT, BatchJobKind.FILE_EXPORT);
    }

    @Test
    @DisplayName("Should resolve a database-load job when the load annotation is present")
    void shouldResolveDatabaseLoadJobWhenLoadPresent() {

        // Arrange
        final FakeSourceAnnotation annotation
            = batch(BATCH_LOAD).with(QUERY_ATTR, LOAD_QUERY).with("sortKey", LEGACY_SORT_KEY);

        // Act
        final BatchConfig config = SourceBatchConfigReader.read(customer(annotation));

        // Assert
        assertThat(config.jobs()).singleElement().satisfies(job -> {

            assertThat(job.kind()).isEqualTo(BatchJobKind.DB_LOAD);
            assertThat(job.name()).isEqualTo("CustomerLoad");
            assertThat(job.query()).isEqualTo(LOAD_QUERY);
            assertThat(job.sortKey()).isEqualTo(LEGACY_SORT_KEY);
        });
        assertThat(config.hasFileJob()).isFalse();
    }

    @Test
    @DisplayName("Should page a database load by id when the load annotation names no sort key")
    void shouldDefaultSortKeyToIdWhenLoadNamesNone() {

        // Arrange
        final FakeSourceAnnotation annotation = batch(BATCH_LOAD).with(QUERY_ATTR, LOAD_QUERY);

        // Act
        final BatchConfig config = SourceBatchConfigReader.read(customer(annotation));

        // Assert
        assertThat(config.jobs()).singleElement().extracting(BatchJobSpec::sortKey).isEqualTo(ID_FIELD);
    }

    @Test
    @DisplayName("Should resolve a messaging-drain job when the drain annotation is present")
    void shouldResolveDrainJobWhenDrainPresent() {

        // Arrange
        final FakeSourceAnnotation annotation
            = batch("BatchDrain").with("source", BatchSource.KAFKA.name()).with("destination", DRAIN_DESTINATION);

        // Act
        final BatchConfig config = SourceBatchConfigReader.read(customer(annotation));

        // Assert
        assertThat(config.jobs()).singleElement().satisfies(job -> {

            assertThat(job.kind()).isEqualTo(BatchJobKind.MSG_DRAIN);
            assertThat(job.source()).isEqualTo(BatchSource.KAFKA);
            assertThat(job.destination()).isEqualTo(DRAIN_DESTINATION);
        });
    }

    @Test
    @DisplayName("Should resolve a custom job when a single job annotation is present")
    void shouldResolveCustomJobWhenSingleBatchJobPresent() {

        // Arrange
        final FakeSourceAnnotation annotation
            = batch("BatchJob").with("name", CUSTOM_JOB_NAME).with("reader", READER_BEAN).with("writer", WRITER_BEAN);

        // Act
        final BatchConfig config = SourceBatchConfigReader.read(customer(annotation));

        // Assert
        assertThat(config.jobs()).singleElement().satisfies(job -> {

            assertThat(job.kind()).isEqualTo(BatchJobKind.CUSTOM);
            assertThat(job.name()).isEqualTo(CUSTOM_JOB_NAME);
            assertThat(job.readerBean()).isEqualTo(READER_BEAN);
            assertThat(job.writerBean()).isEqualTo(WRITER_BEAN);
        });
    }
}
