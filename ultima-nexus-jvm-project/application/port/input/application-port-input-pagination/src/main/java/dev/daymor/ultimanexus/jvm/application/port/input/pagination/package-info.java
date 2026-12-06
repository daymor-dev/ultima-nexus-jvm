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
 * Input port interfaces for paginated query use cases.
 *
 * <p>
 * Application services implement
 * {@link dev.daymor.ultimanexus.jvm.application.port.input.pagination.InputPortFindAll}
 * to expose a {@code findAll(PageRequest, Order)} use case that
 * delegates to an
 * {@link dev.daymor.ultimanexus.jvm.application.port.output.pagination.OutputPortFindAll}
 * on the persistence side.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.port.input.pagination;

import org.jspecify.annotations.NullMarked;
