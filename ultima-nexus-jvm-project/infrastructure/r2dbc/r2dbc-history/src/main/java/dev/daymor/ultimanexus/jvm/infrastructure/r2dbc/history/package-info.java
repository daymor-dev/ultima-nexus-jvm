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
 * The reactive R2DBC audit-history store.
 *
 * <p>
 * Holds {@code R2dbcHistoryStore}, the reactive peer of the blocking
 * {@code JdbcHistoryStore}: it reads an entity's recorded revisions from
 * the shared {@code entity_history} table over a reactive
 * {@code DatabaseClient} and fulfils the neutral
 * {@link dev.daymor.ultimanexus.jvm.application.contract.history.ReactiveHistoryPort},
 * so a WebFlux application reads its audit trail without blocking the event
 * loop. Like the blocking store it works the table directly rather than
 * through a mapped entity, so the framework-owned trail never joins the
 * application's own repository scanning.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.history;

import org.jspecify.annotations.NullMarked;
