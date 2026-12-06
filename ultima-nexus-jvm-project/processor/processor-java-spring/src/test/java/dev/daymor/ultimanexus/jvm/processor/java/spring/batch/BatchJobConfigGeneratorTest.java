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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BatchFormat;
import dev.daymor.ultimanexus.jvm.annotation.BatchSource;
import dev.daymor.ultimanexus.jvm.processor.common.batch.BatchJobKind;
import dev.daymor.ultimanexus.jvm.processor.common.batch.BatchJobSpec;
import dev.daymor.ultimanexus.jvm.processor.java.spring.batch.BatchJobGeneratorConfig.BatchColumn;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link BatchJobConfigGenerator} verifying the generated
 * {@code {Entity}BatchJob} configuration across the four job kinds and the two
 * file formats.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BatchJobConfigGeneratorTest {

    /** The entity package used across the cases. */
    private static final String PACKAGE = "com.example.order";

    /** The entity simple name used across the cases. */
    private static final String ENTITY = "Order";

    /** The processor name stamped onto the generated configuration. */
    private static final String PROCESSOR = "com.example.Processor";

    /** Job-name suffix for the file-export specs. */
    private static final String EXPORT_SUFFIX = "Export";

    /** Job-name suffix for the file-import specs. */
    private static final String IMPORT_SUFFIX = "Import";

    /** Job-name suffix for the DB-load specs. */
    private static final String LOAD_SUFFIX = "Load";

    /** Job-name suffix for the drain specs. */
    private static final String DRAIN_SUFFIX = "Drain";

    /** The generated writer saving each item through the entity's service. */
    private static final String SAVE_WRITER = "service::save";

    /** The processor type a generated or custom step names. */
    private static final String ITEM_PROCESSOR = "ItemProcessor";

    /** The custom-job name reused by the custom specs. */
    private static final String CUSTOM_JOB = "OrderReplay";

    /** The application reader bean a custom spec names. */
    private static final String READER_BEAN = "orderReplayReader";

    /** The application writer bean a custom spec names. */
    private static final String WRITER_BEAN = "orderReplayWriter";

    /** The staging query reused by the DB-load specs. */
    private static final String STAGING_QUERY = "SELECT * FROM staging";

    /** The request DTO type. */
    private static final ClassName REQUEST = ClassName.get(PACKAGE, "OrderRequest");

    /** The response DTO type. */
    private static final ClassName RESPONSE = ClassName.get(PACKAGE, "OrderResponse");

    /** The domain type. */
    private static final ClassName DOMAIN = ClassName.get(PACKAGE, "OrderModel");

    /** The service bean type. */
    private static final ClassName SERVICE = ClassName.get(PACKAGE, "OrderService");

    /** The mapper bean type. */
    private static final ClassName MAPPER = ClassName.get(PACKAGE, "OrderDtoMapper");

    /** The scalar columns bound by the delimited file readers / writers. */
    private static final List<BatchColumn> COLUMNS
        = List.of(new BatchColumn("reference", ClassName.get(String.class)), new BatchColumn("amount", TypeName.INT));

    @Test
    void shouldGenerateCsvImportJobWhenFileImportSpecProvided() {

        final String generated
            = generate(BatchJobSpec.file(BatchJobKind.FILE_IMPORT, ENTITY + IMPORT_SUFFIX, BatchFormat.CSV, 100));

        assertThat(generated).contains("class OrderBatchJob")
            .contains("@Configuration")
            .contains("@EnableBatchProcessing")
            .contains("Job OrderImport(")
            .contains("Step OrderImportStep(")
            .contains("chunk(100)")
            .contains("FlatFileItemReaderBuilder")
            .contains(".delimited().names(\"reference\", \"amount\")")
            .contains(".fieldSetMapper(fieldSet -> new OrderRequest(null, fieldSet.readString(\"reference\"), "
                + "fieldSet.readInt(\"amount\")))")
            .contains("mapper.toDomain(request)")
            .contains(SAVE_WRITER);
    }

    @Test
    void shouldGenerateJsonImportReaderWhenJsonFormatProvided() {

        final String generated
            = generate(BatchJobSpec.file(BatchJobKind.FILE_IMPORT, ENTITY + IMPORT_SUFFIX, BatchFormat.JSON, 50));

        assertThat(generated).contains("JsonItemReaderBuilder")
            .contains("JacksonJsonObjectReader<>(OrderRequest.class)")
            .contains("chunk(50)");
    }

    @Test
    void shouldGeneratePagingExportReaderWhenFileExportSpecProvided() {

        final String generated
            = generate(BatchJobSpec.file(BatchJobKind.FILE_EXPORT, ENTITY + EXPORT_SUFFIX, BatchFormat.CSV, 100));

        assertThat(generated).contains("class OrderExportPagingReader")
            .contains("findAll(query)")
            .contains("PageRequest.ofPage(page++, pageSize, false)")
            .contains("Order.unsorted()")
            .contains("FlatFileItemWriterBuilder")
            .contains("mapper.toResponse(model)");
    }

    @Test
    void shouldStartTheExportReaderOnTheFirstPageWhenFileExportSpecProvided() {

        final String generated
            = generate(BatchJobSpec.file(BatchJobKind.FILE_EXPORT, ENTITY + EXPORT_SUFFIX, BatchFormat.CSV, 100));

        // A bare `private long page;` defaults to 0, and PageRequest rejects it — the export failed on its very
        // first read while every other assertion in this class still passed.
        assertThat(generated).contains("private long page = PageRequest.FIRST_PAGE")
            .doesNotContain("private long page;");
    }

    @Test
    void shouldGenerateJdbcPagingReaderWhenDbLoadSpecProvided() {

        final String generated = generate(BatchJobSpec.dbLoad(ENTITY + LOAD_SUFFIX, STAGING_QUERY, "id", 200));

        assertThat(generated).contains("JdbcPagingItemReaderBuilder")
            .contains(".dataSource(dataSource)")
            .contains(".fromClause(\"(SELECT * FROM staging) batch_src\")")
            .contains(".dataRowMapper(OrderRequest.class)")
            .contains(".sortKeys(Map.of(\"id\", Order.ASCENDING))")
            .contains("final DataSource dataSource) throws Exception");
    }

    @Test
    void shouldGenerateKafkaReaderWhenKafkaDrainSpecProvided() {

        final String generated = generate(BatchJobSpec.drain(ENTITY + DRAIN_SUFFIX, BatchSource.KAFKA, "orders", 100));

        assertThat(generated).contains("@StepScope")
            .contains("KafkaItemReader<String, OrderRequest> OrderDrainReader(")
            .contains("consumerProperties.putAll(consumerFactory.getConfigurationProperties())")
            .contains("consumerProperties.putIfAbsent(ConsumerConfig.GROUP_ID_CONFIG, \"OrderDrain\")")
            .contains("consumerProperties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, "
                + "JacksonJsonDeserializer.class)")
            .contains("probe.partitionsFor(\"orders\")")
            .contains(".topic(\"orders\")")
            .contains(".partitions(partitions)")
            .contains(".partitionOffsets(new HashMap<>())")
            .contains(".pollTimeout(Duration.ofSeconds(5))")
            .doesNotContain(".partitions(0)");
    }

    @Test
    void shouldGenerateJmsReaderWhenJmsDrainSpecProvided() {

        final String generated
            = generate(BatchJobSpec.drain(ENTITY + DRAIN_SUFFIX, BatchSource.JMS, "orders.queue", 100));

        assertThat(generated).contains("JmsItemReaderBuilder")
            .contains("drainTemplate.setDefaultDestinationName(\"orders.queue\")")
            .contains("drainTemplate.setReceiveTimeout(Duration.ofSeconds(5).toMillis())")
            .contains(".jmsTemplate(drainTemplate)")
            .contains(".itemType(OrderRequest.class)");
    }

    @Test
    void shouldInjectApplicationBeansByNameWhenCustomSpecProvided() {

        final String generated
            = generate(BatchJobSpec.custom(CUSTOM_JOB, READER_BEAN, WRITER_BEAN, "orderReplayProcessor", 100));

        assertThat(generated).contains("@Qualifier(\"orderReplayReader\") final ItemReader<OrderModel>")
            .contains("@Qualifier(\"orderReplayWriter\") final ItemWriter<OrderModel>")
            .contains("@Qualifier(\"orderReplayProcessor\") final ItemProcessor<OrderModel, OrderModel>")
            .contains(".<OrderModel, OrderModel>chunk(100)")
            .doesNotContain("ItemReader<OrderModel> OrderReplayReader(")
            .doesNotContain(SAVE_WRITER)
            .doesNotContain("getBean(");
    }

    @Test
    void shouldOmitProcessorWhenCustomSpecNamesNone() {

        final String generated = generate(BatchJobSpec.custom(CUSTOM_JOB, READER_BEAN, WRITER_BEAN, "", 100));

        assertThat(generated).doesNotContain(ITEM_PROCESSOR).doesNotContain(".processor(");
    }

    @Test
    void shouldOmitProcessorWhenTopologyIsSame() {

        final BatchJobGeneratorConfig config = new BatchJobGeneratorConfig(PACKAGE, ENTITY,
            List.of(BatchJobSpec.dbLoad(ENTITY + LOAD_SUFFIX, STAGING_QUERY, "id", 100)), DOMAIN, DOMAIN, DOMAIN,
            SERVICE, null, "", true, COLUMNS, PROCESSOR);

        final String generated = new BatchJobConfigGenerator(config).generate().toString();

        assertThat(generated).doesNotContain(ITEM_PROCESSOR).contains(".dataRowMapper(OrderModel.class)");
    }

    private static String generate(final BatchJobSpec spec) {

        final BatchJobGeneratorConfig config = new BatchJobGeneratorConfig(PACKAGE, ENTITY, List.of(spec), REQUEST,
            RESPONSE, DOMAIN, SERVICE, MAPPER, "toResponse", false, COLUMNS, PROCESSOR);
        return new BatchJobConfigGenerator(config).generate().toString();
    }
}
