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
 * Unit tests for the Spring read-replica routing persistence backend.
 *
 * <p>
 * Covers the thread-local routing hint
 * ({@link dev.daymor.ultimanexus.jvm.infrastructure.spring.persistence.routing.ReplicaRoutingContext}),
 * the read-routing behavior
 * ({@link dev.daymor.ultimanexus.jvm.infrastructure.spring.persistence.routing.ReplicaRoutingPersistenceBehavior}),
 * and the routing datasource's lookup-key resolution
 * ({@link dev.daymor.ultimanexus.jvm.infrastructure.spring.persistence.routing.RoutingDataSource}).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.persistence.routing;

import org.jspecify.annotations.NullMarked;
