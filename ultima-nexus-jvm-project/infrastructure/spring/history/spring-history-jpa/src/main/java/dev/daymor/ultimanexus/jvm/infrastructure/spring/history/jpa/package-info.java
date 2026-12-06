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
 * The JPA-backed audit-history store.
 *
 * <p>
 * The first backend behind the neutral history ports:
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.history.jpa.JdbcHistoryStore}
 * fulfils both the read port and the append-only write port over the shared
 * trail table every audited entity records into, scoping every read by
 * entity and tenant, and
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.history.jpa.HistorySchemaInitializer}
 * provisions that table. The recorded field values are stored through the
 * application's own serializer, behind the codec port.
 * </p>
 *
 * <p>
 * A jOOQ or R2DBC store is a peer implementing the same two ports, never
 * a translation of this one.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.history.jpa;

import org.jspecify.annotations.NullMarked;
