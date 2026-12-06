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
 * Provides the write-side output ports for the application layer.
 *
 * <p>
 * This package contains output port interfaces that define the
 * outbound contracts for write operations (save, delete, update,
 * and partial update). Infrastructure adapters — typically Spring
 * Data repositories or dedicated {@code @Component} classes —
 * implement these interfaces to bridge the application layer to
 * the persistence mechanism.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.port.output.writable;

import org.jspecify.annotations.NullMarked;
