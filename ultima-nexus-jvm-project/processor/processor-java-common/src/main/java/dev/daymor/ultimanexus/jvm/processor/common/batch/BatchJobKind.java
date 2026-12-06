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

/**
 * The kind of generated batch job, one per resolved {@link BatchJobSpec}.
 *
 * <p>
 * The discriminator the batch coordinator switches on to pick which reader /
 * writer a generated {@code {Entity}} batch job emits. Every kind is launched
 * through the same source-agnostic batch port; the kind only decides the shape
 * of the generated Spring Batch step.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    BatchJobSpec
 * @since  0.9.0
 */
public enum BatchJobKind {

    /** A file import — a flat / JSON file is read and each record saved. */
    FILE_IMPORT,

    /** A file export — the datastore is read and written to a flat / JSON file. */
    FILE_EXPORT,

    /** A database ETL load — rows from a source SQL query are read and saved. */
    DB_LOAD,

    /** A messaging drain — a Kafka topic or JMS queue is drained and each record saved. */
    MSG_DRAIN,

    /** A custom job — application-supplied reader / writer beans wired into a chunk step. */
    CUSTOM
}
