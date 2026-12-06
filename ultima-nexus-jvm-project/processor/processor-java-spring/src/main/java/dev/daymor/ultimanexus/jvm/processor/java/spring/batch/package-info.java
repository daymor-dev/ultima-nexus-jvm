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
 * Generators for the batch feature: the {@code {Entity}BatchJob}
 * {@code @Configuration} carrying a Spring Batch 6 job / step / reader /
 * processor / writer set per resolved job, and the
 * {@code {Entity}BatchController} that triggers each job through the
 * vendor-neutral
 * {@code dev.daymor.ultimanexus.jvm.application.contract.batch.BatchJobPort}.
 *
 * <p>
 * The generators cover the four source-agnostic job kinds — file import /
 * export (CSV and JSON), database load, messaging drain, and a custom
 * reader / writer hook — choosing the concrete Spring Batch item
 * implementation per kind while the launch surface stays engine-neutral.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.java.spring.batch;

import org.jspecify.annotations.NullMarked;
