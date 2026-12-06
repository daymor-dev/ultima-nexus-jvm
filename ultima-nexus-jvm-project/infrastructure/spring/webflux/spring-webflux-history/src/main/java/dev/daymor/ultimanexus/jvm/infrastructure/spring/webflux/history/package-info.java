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
 * The reactive audit-history web transport.
 *
 * <p>
 * Holds {@code ReactiveControllerHistory}, the reactive peer of
 * {@code MvcControllerHistory}: it serves an entity's recorded revisions
 * over WebFlux without blocking the event loop, reading through the neutral
 * {@link dev.daymor.ultimanexus.jvm.application.contract.history.ReactiveHistoryPort}
 * and rendering the same flat
 * {@link dev.daymor.ultimanexus.jvm.application.contract.history.HistoryRevisionView}
 * the blocking transport does.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.history;

import org.jspecify.annotations.NullMarked;
