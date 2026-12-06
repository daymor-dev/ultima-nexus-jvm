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
 * Carries the per-request correlation id through a reactive request.
 *
 * <p>
 * A reactive request has no single thread to pin a correlation id to, so the
 * id lives in the Reactor context and is surfaced to SLF4J's thread-scoped
 * MDC by a registered accessor. The filter puts it there; the accessor makes
 * every ordinary logging call see it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.logging;

import org.jspecify.annotations.NullMarked;
