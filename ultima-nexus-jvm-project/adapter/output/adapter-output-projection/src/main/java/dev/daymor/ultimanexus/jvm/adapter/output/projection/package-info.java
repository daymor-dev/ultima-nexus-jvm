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
 * Output adapter interfaces for projected read-side response
 * transformation.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.adapter.output.projection.OutputAdapterFindByIdProjected}
 * and
 * {@link dev.daymor.ultimanexus.jvm.adapter.output.projection.OutputAdapterFindAllProjected}
 * implement the projected output ports and delegate to a
 * data-source-specific query. They carry no {@code Adaptable}
 * pipeline and no source-to-model mapping — a
 * {@link dev.daymor.ultimanexus.jvm.application.contract.projection.Projection}
 * record is the query's row shape and the wire shape — but they
 * keep the persistence backend out of the application and adapter
 * layers and provide the seam for future cross-cutting concerns.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.adapter.output.projection;

import org.jspecify.annotations.NullMarked;
