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
 * Vendor-neutral application-layer metrics contracts.
 *
 * <p>
 * Exposes the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.metrics.MetricsRecorder}
 * port that the generated hexagonal stack uses to record per-operation
 * business metrics (created/updated/deleted counts, bulk batch sizes,
 * async-job durations), the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.metrics.MetricTag}
 * neutral dimension type, and the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.metrics.OperationMetricNames}
 * canonical metric names. Backend-specific implementations live in
 * {@code dev.daymor.ultimanexus.jvm.infrastructure.observation} —
 * this package carries no Spring / Micrometer dependency so the same
 * application code compiles against a future Quarkus / Micronaut
 * backend.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.metrics;

import org.jspecify.annotations.NullMarked;
