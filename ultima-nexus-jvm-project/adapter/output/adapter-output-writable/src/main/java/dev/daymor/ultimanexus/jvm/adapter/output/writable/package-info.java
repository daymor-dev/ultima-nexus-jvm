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
 * Provides the write-side output adapters for the adapter layer.
 *
 * <p>
 * This package contains adapters that implement the application-layer
 * output ports for write operations. Each adapter delegates to a
 * data-source-specific method and uses
 * {@link dev.daymor.ultimanexus.jvm.adapter.Adaptable} and
 * {@link dev.daymor.ultimanexus.jvm.adapter.BiAdaptable} pipelines to
 * convert identifiers, models, and results between the domain layer
 * and the persistence representation.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.adapter.output.writable;

import org.jspecify.annotations.NullMarked;
