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
 * Functional test interfaces for the generated batch jobs.
 *
 * <p>
 * {@link FTBatchImportExportTest} uploads a file to the {@code @BatchImport} job,
 * lists the imported rows back and runs the {@code @BatchExport} job.
 * {@link FTBatchLoadTest} runs the {@code @BatchLoad} job and asserts the
 * collection grew by every row the run wrote; {@link FTBatchDrainTest}
 * publishes messages, runs the {@code @BatchDrain} job and asserts each became a
 * row; {@link FTBatchCustomJobTest} runs a {@code @BatchJob} and asserts it
 * reached the application's writer. Every run suite asserts the batch run's own
 * exit status, not only that its launch returned. {@link KafkaContainerTestConfig}
 * supplies the broker a Kafka drain reads from.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.functional.spring.batch;

import org.jspecify.annotations.NullMarked;
