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
 * DSL-JSON adapter for the framework's vendor-neutral
 * {@code @RestrictedField} substrate.
 *
 * <p>
 * The package wraps the runtime-discovered per-DTO writer and reader
 * that DSL-JSON builds for each restricted DTO class. On the write
 * path, the wrapper emits the underlying converter's JSON into a
 * scratch buffer, parses it as a {@code Map<String, Object>}, blanks
 * or rewrites entries whose field name is gated against the current
 * principal, then re-serialises the masked map. On the read path,
 * the wrapper materialises the JSON into a {@code LinkedHashMap},
 * rejects unauthorised writes by throwing
 * {@link dev.daymor.ultimanexus.jvm.application.exception.RestrictedFieldWriteException}
 * (HTTP 403), then re-serialises the surviving keys and delegates to
 * the underlying converter to obtain the DTO instance.
 * </p>
 *
 * <p>
 * The wrapper installs itself through the existing
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonCustomizer}
 * seam, so the same DSL-JSON engine drives both the
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonSerializer}
 * direct-byte path and the Spring MVC
 * {@code DslJsonHttpMessageConverter} request/response path with no
 * additional wiring.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.dsljson.security;

import org.jspecify.annotations.NullMarked;
