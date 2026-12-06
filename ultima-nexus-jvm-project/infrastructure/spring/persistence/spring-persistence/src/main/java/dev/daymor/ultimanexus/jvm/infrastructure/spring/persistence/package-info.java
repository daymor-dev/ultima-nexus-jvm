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
 * Spring backends for the vendor-neutral persistence-behavior SPI.
 *
 * <p>
 * Provides the
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.persistence.RetryPersistenceBehavior}
 * over Spring Framework's native {@code RetryTemplate} (built from a neutral
 * {@code RetryPolicy} by
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.persistence.RetryPolicyFactory})
 * and the
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.persistence.PortMetricsPersistenceBehavior}
 * over the neutral {@code MetricsRecorder}. Each implements the
 * {@code PersistenceBehavior} SPI from
 * {@code dev.daymor.ultimanexus.jvm.application.contract.persistence}, so a policy
 * can wrap a generated output port with transient-failure retry and store-round-
 * trip metrics without touching the use case that drives it. Read-replica routing
 * ships in the companion {@code spring-persistence-routing} module.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.persistence;

import org.jspecify.annotations.NullMarked;
