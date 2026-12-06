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
 * Vendor-neutral application-layer security contracts.
 *
 * <p>
 * Exposes a stable {@link dev.daymor.ultimanexus.jvm.application.contract.security.Principal}
 * record, the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor}
 * SPI that returns the currently-authenticated principal, and the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.security.FieldAuthorizer}
 * SPI consulted by generated DTO mappers for per-field read /
 * write authorization. Spring-specific implementations live in
 * {@code dev.daymor.ultimanexus.jvm.infrastructure.spring.security}
 * — this package keeps the hexagonal-architecture inward-dependency
 * rule intact by carrying no Spring / Jakarta dependency.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.security;

import org.jspecify.annotations.NullMarked;
