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
 * Spring Boot auto-configuration wiring the Micrometer
 * {@code ObservedAspect} and the framework observation convention.
 *
 * <p>
 * The generated {@code @Service} classes carry a class-level
 * {@code @Observed}; this auto-configuration supplies the
 * {@code ObservedAspect} that turns those annotations into running
 * observations and registers the
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.observation.FrameworkObservationConvention}
 * so the resulting spans and metrics carry framework-standard names
 * and tags.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.observation;

import org.jspecify.annotations.NullMarked;
