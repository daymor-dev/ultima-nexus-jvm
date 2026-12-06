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
 * Input port interfaces for projected query use cases.
 *
 * <p>
 * Application services implement
 * {@link dev.daymor.ultimanexus.jvm.application.port.input.projection.InputPortFindByIdProjected}
 * and
 * {@link dev.daymor.ultimanexus.jvm.application.port.input.projection.InputPortFindAllProjected}
 * to expose find-by-id and paginated find-all use cases that
 * return a
 * {@link dev.daymor.ultimanexus.jvm.application.contract.projection.Projection}
 * record instead of the full entity. Each interface ships a
 * default implementation that delegates to the matching output
 * port.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.port.input.projection;

import org.jspecify.annotations.NullMarked;
