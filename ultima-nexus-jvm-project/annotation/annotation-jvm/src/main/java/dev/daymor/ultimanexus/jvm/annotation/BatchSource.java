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

/**
 * The message broker a {@link BatchDrain} job reads its records from.
 *
 * <p>
 * Selects which Spring Batch messaging reader the generated drain job uses.
 * The concrete broker connection is a deployment concern configured through the
 * usual Spring Boot properties; the annotation only names which kind of reader
 * to generate.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    BatchDrain
 * @since  0.9.0
 */
public enum BatchSource {

    /**
     * An Apache Kafka topic. The generated job uses a {@code KafkaItemReader},
     * which records partition offsets in the execution context so a restarted
     * drain resumes where it left off.
     */
    KAFKA,

    /**
     * A JMS queue. The generated job uses a {@code JmsItemReader} bound to the
     * configured connection factory.
     */
    JMS
}
