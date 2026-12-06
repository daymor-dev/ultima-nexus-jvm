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
 * Micrometer Observation infrastructure applying the
 * framework-standard naming and tagging policy to observations
 * created by the generated {@code @Observed} weave.
 *
 * <p>
 * Micrometer's Observation API is itself the vendor-neutral
 * abstraction: a single {@code Observation} feeds both metrics
 * (Prometheus, OTLP, ...) and traces (OpenTelemetry, Brave, ...)
 * through whichever bridge the application places on its classpath.
 * The framework therefore does not introduce its own recorder SPI;
 * it contributes one
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.observation.FrameworkObservationConvention}
 * that overrides naming and low-cardinality tagging for the
 * observations the generated class-level {@code @Observed}
 * produces.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.observation;

import org.jspecify.annotations.NullMarked;
