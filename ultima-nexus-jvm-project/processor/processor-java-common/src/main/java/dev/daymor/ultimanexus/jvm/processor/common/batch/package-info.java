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
 * Vendor-neutral resolution of the {@code @BatchImport} and
 * {@code @BatchExport} annotations into a
 * {@link dev.daymor.ultimanexus.jvm.processor.common.batch.BatchConfig} the
 * batch job and controller generators consume.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.processor.common.batch.SourceBatchConfigReader#read(dev.daymor.ultimanexus.jvm.processor.source.SourceType)}
 * reads the batch annotations from a source entity and produces a
 * {@link dev.daymor.ultimanexus.jvm.processor.common.batch.BatchConfig}.
 * {@link dev.daymor.ultimanexus.jvm.processor.common.batch.BatchConfig#disabled()}
 * is returned when neither annotation is present.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.batch;

import org.jspecify.annotations.NullMarked;
