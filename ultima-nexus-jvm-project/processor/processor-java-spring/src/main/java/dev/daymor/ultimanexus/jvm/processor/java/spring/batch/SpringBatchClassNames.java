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

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * Centralised {@link ClassName} constants for the Spring Batch types and the
 * batch contract / web types emitted into a generated {@code {Entity}BatchJob}
 * configuration and {@code {Entity}BatchController}.
 *
 * <p>
 * Mirrors the {@code SpringFileClassNames} convention: the batch generators
 * reference these constants rather than inlining
 * {@code ClassName.get(package, name)} string pairs. The Spring Batch item and
 * infrastructure types moved package in Spring Batch 6, so the constants
 * capture the current {@code org.springframework.batch.*} layout in one place.
 * </p>
 *
 * {@snippet :
 * FieldSpec.builder(SpringBatchClassNames.JOB, "job").build();
 * }
 *
 * @author Malcolm Rozé
 * @see    "dev.daymor.ultimanexus.jvm.application.contract.batch.BatchJobPort"
 * @since  0.9.0
 */
@Internal
@SuppressWarnings({
    "PMD.DataClass", "PMD.LongVariable"
})
public final class SpringBatchClassNames {

    /** {@code Job} — the Spring Batch job the generated configuration builds. */
    public static final ClassName JOB = ClassName.get(Packages.BATCH_JOB, "Job");

    /** {@code JobBuilder} — assembles the job from its start step. */
    public static final ClassName JOB_BUILDER = ClassName.get(Packages.BATCH_JOB_BUILDER, "JobBuilder");

    /** {@code Step} — the chunk-oriented step the job runs. */
    public static final ClassName STEP = ClassName.get(Packages.BATCH_STEP, "Step");

    /** {@code StepBuilder} — assembles the chunk step. */
    public static final ClassName STEP_BUILDER = ClassName.get(Packages.BATCH_STEP_BUILDER, "StepBuilder");

    /** {@code JobRepository} — the repository the builders bind to. */
    public static final ClassName JOB_REPOSITORY = ClassName.get(Packages.BATCH_REPOSITORY, "JobRepository");

    /** {@code ItemProcessor} — the request-to-model / model-to-response step processor. */
    public static final ClassName ITEM_PROCESSOR = ClassName.get(Packages.BATCH_ITEM, "ItemProcessor");

    /** {@code ItemReader} — the read side of a chunk step. */
    public static final ClassName ITEM_READER = ClassName.get(Packages.BATCH_ITEM, "ItemReader");

    /** {@code ItemWriter} — the write side of a chunk step. */
    public static final ClassName ITEM_WRITER = ClassName.get(Packages.BATCH_ITEM, "ItemWriter");

    /** {@code FlatFileItemReaderBuilder} — assembles the delimited CSV reader. */
    public static final ClassName FLAT_FILE_ITEM_READER_BUILDER
        = ClassName.get(Packages.BATCH_FILE_BUILDER, "FlatFileItemReaderBuilder");

    /** {@code FlatFileItemReader} — the concrete delimited CSV reader type the step-scoped bean returns. */
    public static final ClassName FLAT_FILE_ITEM_READER = ClassName.get(Packages.BATCH_FILE, "FlatFileItemReader");

    /** {@code FlatFileItemWriterBuilder} — assembles the delimited CSV writer. */
    public static final ClassName FLAT_FILE_ITEM_WRITER_BUILDER
        = ClassName.get(Packages.BATCH_FILE_BUILDER, "FlatFileItemWriterBuilder");

    /** {@code FlatFileItemWriter} — the concrete delimited CSV writer type the step-scoped bean returns. */
    public static final ClassName FLAT_FILE_ITEM_WRITER = ClassName.get(Packages.BATCH_FILE, "FlatFileItemWriter");

    /** {@code JsonItemReaderBuilder} — assembles the JSON-array reader. */
    public static final ClassName JSON_ITEM_READER_BUILDER
        = ClassName.get(Packages.BATCH_JSON_BUILDER, "JsonItemReaderBuilder");

    /** {@code JsonItemReader} — the concrete JSON-array reader type the step-scoped bean returns. */
    public static final ClassName JSON_ITEM_READER = ClassName.get(Packages.BATCH_JSON, "JsonItemReader");

    /** {@code JsonFileItemWriterBuilder} — assembles the JSON-array writer. */
    public static final ClassName JSON_FILE_ITEM_WRITER_BUILDER
        = ClassName.get(Packages.BATCH_JSON_BUILDER, "JsonFileItemWriterBuilder");

    /** {@code JsonFileItemWriter} — the concrete JSON-array writer type the step-scoped bean returns. */
    public static final ClassName JSON_FILE_ITEM_WRITER = ClassName.get(Packages.BATCH_JSON, "JsonFileItemWriter");

    /** {@code JacksonJsonObjectReader} — the JSON reader's per-item unmarshaller. */
    public static final ClassName JACKSON_JSON_OBJECT_READER
        = ClassName.get(Packages.BATCH_JSON, "JacksonJsonObjectReader");

    /** {@code JacksonJsonObjectMarshaller} — the JSON writer's per-item marshaller. */
    public static final ClassName JACKSON_JSON_OBJECT_MARSHALLER
        = ClassName.get(Packages.BATCH_JSON, "JacksonJsonObjectMarshaller");

    /** {@code JdbcPagingItemReaderBuilder} — assembles the paging JDBC reader for a DB-load job. */
    public static final ClassName JDBC_PAGING_ITEM_READER_BUILDER
        = ClassName.get(Packages.BATCH_DATABASE_BUILDER, "JdbcPagingItemReaderBuilder");

    /** {@code Order} — the JDBC paging reader's per-sort-key direction. */
    public static final ClassName BATCH_DB_ORDER = ClassName.get(Packages.BATCH_DATABASE, "Order");

    /** {@code DataSource} — the source of a DB-load job's rows. */
    public static final ClassName DATA_SOURCE = ClassName.get(Packages.JAVAX_SQL, "DataSource");

    /** {@code KafkaItemReaderBuilder} — assembles the Kafka reader for a Kafka drain job. */
    public static final ClassName KAFKA_ITEM_READER_BUILDER
        = ClassName.get(Packages.BATCH_KAFKA_BUILDER, "KafkaItemReaderBuilder");

    /** {@code KafkaItemReader} — the step-scoped Kafka drain reader, typed concretely so its stream is opened. */
    public static final ClassName KAFKA_ITEM_READER = ClassName.get(Packages.BATCH_KAFKA, "KafkaItemReader");

    /** {@code ConsumerFactory} — the application's Kafka consumer settings a drain reader starts from. */
    public static final ClassName CONSUMER_FACTORY = ClassName.get(Packages.SPRING_KAFKA_CORE, "ConsumerFactory");

    /** {@code Consumer} — the short-lived consumer that discovers a drained topic's partitions. */
    public static final ClassName KAFKA_CONSUMER = ClassName.get(Packages.KAFKA_CONSUMER, "Consumer");

    /** {@code ConsumerConfig} — the Kafka consumer property names a drain reader sets. */
    public static final ClassName CONSUMER_CONFIG = ClassName.get(Packages.KAFKA_CONSUMER, "ConsumerConfig");

    /** {@code PartitionInfo} — one partition of a drained topic. */
    public static final ClassName PARTITION_INFO = ClassName.get(Packages.KAFKA_COMMON, "PartitionInfo");

    /** {@code StringDeserializer} — decodes a drained record's key. */
    public static final ClassName STRING_DESERIALIZER
        = ClassName.get(Packages.KAFKA_SERIALIZATION, "StringDeserializer");

    /** {@code JacksonJsonDeserializer} — decodes a drained record's JSON value onto the job's item type. */
    public static final ClassName JACKSON_JSON_DESERIALIZER
        = ClassName.get(Packages.SPRING_KAFKA_SERIALIZER, "JacksonJsonDeserializer");

    /** {@code JmsItemReaderBuilder} — assembles the JMS reader for a JMS drain job. */
    public static final ClassName JMS_ITEM_READER_BUILDER
        = ClassName.get(Packages.BATCH_JMS_BUILDER, "JmsItemReaderBuilder");

    /** {@code JmsTemplate} — the JMS reader's connection template. */
    public static final ClassName JMS_TEMPLATE = ClassName.get(Packages.SPRING_JMS_CORE, "JmsTemplate");

    /** {@code PlatformTransactionManager} — the chunk-step transaction boundary. */
    public static final ClassName TRANSACTION_MANAGER = ClassName.get(Packages.SPRING_TX, "PlatformTransactionManager");

    /** {@code EnableBatchProcessing} — activates the batch infrastructure on the config. */
    public static final ClassName ENABLE_BATCH_PROCESSING
        = ClassName.get(Packages.BATCH_ANNOTATION, "EnableBatchProcessing");

    /** {@code BatchJobPort} — the vendor-neutral job launcher the controller injects. */
    public static final ClassName BATCH_JOB_PORT = ClassName.get(Packages.CONTRACT_BATCH, "BatchJobPort");

    /** {@code BatchJobRequest} — the vendor-neutral run request. */
    public static final ClassName BATCH_JOB_REQUEST = ClassName.get(Packages.CONTRACT_BATCH, "BatchJobRequest");

    /** {@code Resource} — the staged readable / writable file a file job binds to. */
    public static final ClassName RESOURCE = ClassName.get(Packages.SPRING_CORE_IO, "Resource");

    /** {@code WritableResource} — the staged writable file a file export writes to. */
    public static final ClassName WRITABLE_RESOURCE = ClassName.get(Packages.SPRING_CORE_IO, "WritableResource");

    /** {@code BatchFileResource} — stages a stored object to a local resource for a file job. */
    public static final ClassName BATCH_FILE_RESOURCE = ClassName.get(Packages.BATCH_BRIDGE, "BatchFileResource");

    /** {@code AsyncOperationResponder} — dispatches the run and returns 202 + Location. */
    public static final ClassName ASYNC_OPERATION_RESPONDER
        = ClassName.get(Packages.MVC_ASYNC, "AsyncOperationResponder");

    /** {@code MultipartFile} — the uploaded import part. */
    public static final ClassName MULTIPART_FILE = ClassName.get(Packages.SPRING_MULTIPART, "MultipartFile");

    /** {@code RequestPart} — binds the multipart part. */
    public static final ClassName REQUEST_PART = ClassName.get(Packages.SPRING_WEB_BIND, "RequestPart");

    /** {@code PostMapping} — maps the import / export trigger endpoints. */
    public static final ClassName POST_MAPPING = ClassName.get(Packages.SPRING_WEB_BIND, "PostMapping");

    /** {@code RestController} — marks the generated batch controller. */
    public static final ClassName REST_CONTROLLER = ClassName.get(Packages.SPRING_WEB_BIND, "RestController");

    /** {@code RequestMapping} — sets the batch controller base path. */
    public static final ClassName REQUEST_MAPPING = ClassName.get(Packages.SPRING_WEB_BIND, "RequestMapping");

    /** {@code ResponseEntity} — the trigger endpoints' return wrapper. */
    public static final ClassName RESPONSE_ENTITY = ClassName.get(Packages.SPRING_HTTP, "ResponseEntity");

    /** {@code Configuration} — marks the generated batch-job configuration. */
    public static final ClassName CONFIGURATION = ClassName.get(Packages.SPRING_CONTEXT, "Configuration");

    /** {@code Bean} — marks each generated job / step / reader / writer factory method. */
    public static final ClassName BEAN = ClassName.get(Packages.SPRING_CONTEXT, "Bean");

    /** {@code StepScope} — scopes the reader / writer to the running step for late binding. */
    public static final ClassName STEP_SCOPE = ClassName.get(Packages.BATCH_ANNOTATION, "StepScope");

    /** {@code Value} — late-binds a job parameter into a step-scoped bean. */
    public static final ClassName VALUE = ClassName.get(Packages.SPRING_BEANS_ANNOTATION, "Value");

    /** {@code Qualifier} — selects the application-supplied reader, processor or writer of a custom job by name. */
    public static final ClassName QUALIFIER = ClassName.get(Packages.SPRING_BEANS_ANNOTATION, "Qualifier");

    private SpringBatchClassNames() {

        // Not instantiable
    }

    /**
     * Package-name constants used by the outer class fields. Nested to mirror
     * the {@code SpringFileClassNames.Packages} convention.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    static final class Packages {

        /** Spring Batch core job package. */
        static final String BATCH_JOB = "org.springframework.batch.core.job";

        /** Spring Batch job-builder package. */
        static final String BATCH_JOB_BUILDER = "org.springframework.batch.core.job.builder";

        /** Spring Batch step package. */
        static final String BATCH_STEP = "org.springframework.batch.core.step";

        /** Spring Batch step-builder package. */
        static final String BATCH_STEP_BUILDER = "org.springframework.batch.core.step.builder";

        /** Spring Batch repository package. */
        static final String BATCH_REPOSITORY = "org.springframework.batch.core.repository";

        /** Spring Batch configuration-annotation package. */
        static final String BATCH_ANNOTATION = "org.springframework.batch.core.configuration.annotation";

        /** Spring Batch infrastructure item package. */
        static final String BATCH_ITEM = "org.springframework.batch.infrastructure.item";

        /** Spring Batch infrastructure flat-file package. */
        static final String BATCH_FILE = "org.springframework.batch.infrastructure.item.file";

        /** Spring Batch infrastructure flat-file builder package. */
        static final String BATCH_FILE_BUILDER = "org.springframework.batch.infrastructure.item.file.builder";

        /** Spring Batch infrastructure JSON package. */
        static final String BATCH_JSON = "org.springframework.batch.infrastructure.item.json";

        /** Spring Batch infrastructure JSON builder package. */
        static final String BATCH_JSON_BUILDER = "org.springframework.batch.infrastructure.item.json.builder";

        /** Spring Batch infrastructure database package. */
        static final String BATCH_DATABASE = "org.springframework.batch.infrastructure.item.database";

        /** Spring Batch infrastructure database builder package. */
        static final String BATCH_DATABASE_BUILDER = "org.springframework.batch.infrastructure.item.database.builder";

        /** Spring Batch infrastructure Kafka package. */
        static final String BATCH_KAFKA = "org.springframework.batch.infrastructure.item.kafka";

        /** Spring Batch infrastructure Kafka builder package. */
        static final String BATCH_KAFKA_BUILDER = "org.springframework.batch.infrastructure.item.kafka.builder";

        /** Spring Batch infrastructure JMS builder package. */
        static final String BATCH_JMS_BUILDER = "org.springframework.batch.infrastructure.item.jms.builder";

        /** Jakarta SQL package. */
        static final String JAVAX_SQL = "javax.sql";

        /** Spring JMS core package. */
        static final String SPRING_JMS_CORE = "org.springframework.jms.core";

        /** Spring for Apache Kafka core package. */
        static final String SPRING_KAFKA_CORE = "org.springframework.kafka.core";

        /** Spring for Apache Kafka serializer package. */
        static final String SPRING_KAFKA_SERIALIZER = "org.springframework.kafka.support.serializer";

        /** Kafka client consumer package. */
        static final String KAFKA_CONSUMER = "org.apache.kafka.clients.consumer";

        /** Kafka client common package. */
        static final String KAFKA_COMMON = "org.apache.kafka.common";

        /** Kafka client serialization package. */
        static final String KAFKA_SERIALIZATION = "org.apache.kafka.common.serialization";

        /** Spring core IO package. */
        static final String SPRING_CORE_IO = "org.springframework.core.io";

        /** Batch file-staging bridge package. */
        static final String BATCH_BRIDGE = "dev.daymor.ultimanexus.jvm.infrastructure.spring.batch.file";

        /** Application-layer batch contract package. */
        static final String CONTRACT_BATCH = "dev.daymor.ultimanexus.jvm.application.contract.batch";

        /** Async operation runtime package. */
        static final String MVC_ASYNC = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.async";

        /** Spring web bind-annotation package. */
        static final String SPRING_WEB_BIND = "org.springframework.web.bind.annotation";

        /** Spring multipart package. */
        static final String SPRING_MULTIPART = "org.springframework.web.multipart";

        /** Spring HTTP package. */
        static final String SPRING_HTTP = "org.springframework.http";

        /** Spring context-annotation package. */
        static final String SPRING_CONTEXT = "org.springframework.context.annotation";

        /** Spring beans-factory annotation package. */
        static final String SPRING_BEANS_ANNOTATION = "org.springframework.beans.factory.annotation";

        /** Spring transaction package. */
        static final String SPRING_TX = "org.springframework.transaction";

        private Packages() {

            // Not instantiable
        }
    }
}
