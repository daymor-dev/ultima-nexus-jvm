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

package dev.daymor.ultimanexus.jvm.processor.java.spring.batch;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BatchFormat;
import dev.daymor.ultimanexus.jvm.annotation.BatchSource;
import dev.daymor.ultimanexus.jvm.processor.common.batch.BatchJobKind;
import dev.daymor.ultimanexus.jvm.processor.common.batch.BatchJobSpec;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link BatchControllerGenerator} verifying the generated
 * {@code {Entity}BatchController} trigger endpoints and the file-job-only
 * bridge injection.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BatchControllerGeneratorTest {

    /** The entity package used across the cases. */
    private static final String PACKAGE = "com.example.order";

    /** The entity simple name used across the cases. */
    private static final String ENTITY = "Order";

    /** The entity REST base path. */
    private static final String REST_PATH = "/orders";

    /** The processor name stamped onto the generated controller. */
    private static final String PROCESSOR = "com.example.Processor";

    /** The file-import job name reused across the cases. */
    private static final String IMPORT_JOB = "OrderImport";

    /** The generated file-resource controller parameter. */
    private static final String FILE_RESOURCE_PARAM = "BatchFileResource batchFileResource";

    /** The generated import-trigger POST mapping. */
    private static final String IMPORT_MAPPING = "@PostMapping(\"/orderimport\")";

    @Test
    void shouldGenerateImportTriggerStagingThroughBridgeWhenFileImportPresent() {

        final String generated
            = generate(BatchJobSpec.file(BatchJobKind.FILE_IMPORT, IMPORT_JOB, BatchFormat.CSV, 100));

        assertThat(generated).contains("class OrderBatchController")
            .contains("@RequestMapping(\"/orders/batch\")")
            .contains(FILE_RESOURCE_PARAM)
            .contains(IMPORT_MAPPING)
            .contains("batchFileResource.stage(file)")
            .contains("BatchJobRequest.of(\"OrderImport\", Map.of(\"ultimaNexus.batch.storageKey\", key))");
    }

    @Test
    void shouldMintKeyForExportTriggerWhenFileExportPresent() {

        final String generated
            = generate(BatchJobSpec.file(BatchJobKind.FILE_EXPORT, "OrderExport", BatchFormat.JSON, 100));

        assertThat(generated).contains("batchFileResource.mintKey()")
            .contains("BatchJobRequest.of(\"OrderExport\", Map.of(\"ultimaNexus.batch.storageKey\", key))");
    }

    @Test
    void shouldOmitBridgeWhenNoFileJobPresent() {

        final String generated = generate(BatchJobSpec.dbLoad("OrderLoad", "SELECT * FROM staging", "id", 100));

        assertThat(generated).doesNotContain("BatchFileResource")
            .contains("@PostMapping(\"/orderload\")")
            .contains("batchJobPort.run(BatchJobRequest.of(\"OrderLoad\"))");
    }

    @Test
    void shouldGenerateOneTriggerPerJobWhenMultipleJobsPresent() {

        final String generated = generate(BatchJobSpec.file(BatchJobKind.FILE_IMPORT, IMPORT_JOB, BatchFormat.CSV, 100),
            BatchJobSpec.drain("OrderDrain", BatchSource.KAFKA, "orders", 100));

        assertThat(generated).contains(IMPORT_MAPPING)
            .contains("@PostMapping(\"/orderdrain\")")
            .contains(FILE_RESOURCE_PARAM);
    }

    private static String generate(final BatchJobSpec... specs) {

        final BatchControllerGeneratorConfig config
            = new BatchControllerGeneratorConfig(PACKAGE, ENTITY, REST_PATH, List.of(specs), PROCESSOR);
        return new BatchControllerGenerator(config).generate().toString();
    }
}
