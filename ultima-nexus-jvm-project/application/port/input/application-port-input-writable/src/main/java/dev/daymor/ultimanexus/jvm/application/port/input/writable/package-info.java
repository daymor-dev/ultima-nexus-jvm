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
 * Provides the write-side input ports for the application layer.
 *
 * <p>
 * This package contains input port interfaces that implement the
 * write-side contracts (save, delete, update, and partial update)
 * with ready-to-use default methods. Each input port validates
 * incoming data (for example, ID consistency and entity existence)
 * before delegating to the corresponding output port, throwing
 * {@link dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException}
 * or
 * {@link dev.daymor.ultimanexus.jvm.application.exception.NotFoundException}
 * as appropriate.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.port.input.writable;

import org.jspecify.annotations.NullMarked;
