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

/**
 * Focused annotation-driven example demonstrating the generated batch jobs.
 *
 * <p>
 * One entity per job kind shows the generated Spring Batch jobs and their
 * trigger endpoints: {@code @BatchImport} and {@code @BatchExport} stream
 * records to and from a CSV file, {@code @BatchLoad} pages the rows of a legacy
 * table into a collection, and {@code @BatchDrain} ingests the backlog of a
 * Kafka topic.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.example.spring.crud.batch;

import org.jspecify.annotations.NullMarked;
