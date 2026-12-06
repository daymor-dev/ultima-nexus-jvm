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
 * Provides the exception hierarchy for the application layer.
 *
 * <p>
 * This package defines the standard exceptions thrown by input ports
 * and application services within the Ultima Nexus hexagonal
 * architecture. The hierarchy is rooted in
 * {@link dev.daymor.ultimanexus.jvm.application.exception.BaseException},
 * which pairs a machine-readable error code with a human-readable
 * message. Concrete subclasses include
 * {@link dev.daymor.ultimanexus.jvm.application.exception.NotFoundException}
 * for missing entities and
 * {@link dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException}
 * for client validation failures.
 * </p>
 *
 * <p>
 * Every {@code BaseException} can be converted to a
 * {@link dev.daymor.ultimanexus.jvm.application.exception.BaseError}
 * DTO via {@code toError()}, enabling adapter layers to serialize
 * error details into API responses without depending on the
 * exception classes themselves.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.exception;

import org.jspecify.annotations.NullMarked;
