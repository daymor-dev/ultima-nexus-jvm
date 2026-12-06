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
 * Vendor-neutral application-layer logging contracts.
 *
 * <p>
 * Exposes the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.logging.LoggingContext}
 * port that binds and unbinds correlation keys onto the per-thread
 * logging diagnostic context, and the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.logging.CorrelationKeys}
 * canonical key set (request id, tenant id, trace id, span id) used by
 * the per-request correlation filter to stamp every log record emitted
 * during a request with the same identifier. Backend-specific
 * implementations live in
 * {@code dev.daymor.ultimanexus.jvm.infrastructure.spring.logging} —
 * this package carries no Spring / SLF4J dependency so the same
 * application code compiles against a future Quarkus / Micronaut
 * backend.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.logging;

import org.jspecify.annotations.NullMarked;
