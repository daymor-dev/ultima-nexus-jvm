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
 * Opt-in messaging drain for a generated CRUD entity.
 *
 * <p>
 * Presence of {@code @BatchDrain} on the spec record (or class) wires the
 * generated stack with a Spring Batch job that drains a message
 * {@link #destination()} — a Kafka topic or a JMS queue, per {@link #source()}
 * — and saves each consumed record into the datastore, plus a trigger endpoint
 * ({@code POST /{path}/batch/drain}) that launches the job asynchronously and
 * answers {@code 202 Accepted} with a {@code Location} pointing at the
 * job-status resource. It bulk-ingests a backlog of messages into the
 * datastore, complementing the framework's streaming message-driven input
 * adapter.
 * </p>
 *
 * <p>
 * The job maps each message payload onto the entity's generated request record
 * and drives the entity's save use case, and completes once the destination has
 * stayed empty for five seconds. A Kafka drain decodes each record value from
 * JSON, reads every partition of the topic and commits the offsets of its
 * consumer group — the job name unless {@code spring.kafka.consumer.group-id}
 * names one — so the next drain ingests only what was published since. A JMS
 * drain converts each message with the application {@code JmsTemplate}'s message
 * converter. The broker connection is configured through the usual Spring Boot
 * properties; the annotation only names the destination. The entity must
 * declare a DTO topology ({@code @GenerateDto(mode = SINGLE)} or {@code SPLIT})
 * so there is a request record to map onto.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @GenerateDto(mode = GenerateDtoMode.SINGLE)
 * @BatchDrain(source = BatchSource.KAFKA, destination = "orders", chunkSize = 500)
 * public record Order(@Nullable UUID id, String reference) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    BatchSource
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface BatchDrain {

    /**
     * The broker the job reads records from.
     *
     * @return the message source; defaults to {@link BatchSource#KAFKA}
     */
    BatchSource source() default BatchSource.KAFKA;

    /**
     * The destination the job drains — a Kafka topic name or a JMS queue name.
     *
     * @return the topic or queue name
     */
    String destination();

    /**
     * The chunk size — the number of messages consumed, mapped, and saved in
     * one transaction before the next chunk starts.
     *
     * @return the chunk size; defaults to {@code 100}
     */
    int chunkSize() default 100;
}
