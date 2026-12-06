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
 * Spring read-replica routing backend for the vendor-neutral
 * persistence-behavior SPI.
 *
 * <p>
 * Provides the
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.persistence.routing.RoutingDataSource}
 * over Spring Framework's {@code AbstractRoutingDataSource}, the thread-local
 * routing hint
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.persistence.routing.ReplicaRoutingContext},
 * and the
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.persistence.routing.ReplicaRoutingPersistenceBehavior}
 * that implements the {@code PersistenceBehavior} SPI from
 * {@code dev.daymor.ultimanexus.jvm.application.contract.persistence}. A
 * {@code READ} call flowing through the behavior marks the thread as
 * replica-preferred so the routing datasource sends it to the read replica,
 * while a {@code WRITE} passes through untouched and lands on the primary — all
 * without the use case knowing a replica exists.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.persistence.routing;

import org.jspecify.annotations.NullMarked;
