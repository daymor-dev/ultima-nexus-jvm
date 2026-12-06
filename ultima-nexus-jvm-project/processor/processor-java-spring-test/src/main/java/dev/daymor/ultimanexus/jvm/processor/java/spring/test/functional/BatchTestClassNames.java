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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Class names of the functional-test mixins and fixtures that run an entity's
 * generated batch jobs.
 *
 * <p>
 * Each batch job kind has its own suite — the file import / export round-trip,
 * the database load, the messaging drain and the custom job — and a Kafka
 * drain also needs a broker and a way to publish to it, so those types are kept
 * together here.
 * </p>
 *
 * {@snippet :
 * interfaces.add(BatchTestClassNames.FT_BATCH_LOAD_TEST);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class BatchTestClassNames {

    /** Framework {@code FTBatchImportExportTest}. */
    static final ClassName FT_BATCH_IMPORT_EXPORT_TEST
        = ClassName.get(SpringTestClassNames.FT_BATCH_PKG, "FTBatchImportExportTest");

    /** Framework {@code FTBatchLoadTest}. */
    static final ClassName FT_BATCH_LOAD_TEST = ClassName.get(SpringTestClassNames.FT_BATCH_PKG, "FTBatchLoadTest");

    /** Framework {@code FTBatchDrainTest}. */
    static final ClassName FT_BATCH_DRAIN_TEST = ClassName.get(SpringTestClassNames.FT_BATCH_PKG, "FTBatchDrainTest");

    /** Framework {@code FTBatchCustomJobTest}. */
    static final ClassName FT_BATCH_CUSTOM_JOB_TEST
        = ClassName.get(SpringTestClassNames.FT_BATCH_PKG, "FTBatchCustomJobTest");

    /** Framework {@code KafkaContainerTestConfig}, the broker a Kafka drain reads from. */
    static final ClassName KAFKA_CONTAINER_TEST_CONFIG
        = ClassName.get(SpringTestClassNames.FT_BATCH_PKG, "KafkaContainerTestConfig");

    /** Spring for Apache Kafka's {@code KafkaTemplate}, which publishes the drained messages. */
    static final ClassName KAFKA_TEMPLATE = ClassName.get("org.springframework.kafka.core", "KafkaTemplate");

    private BatchTestClassNames() {

        // Not instantiable
    }
}
