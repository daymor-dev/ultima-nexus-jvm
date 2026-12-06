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
 * Actuator health contributors for framework-specific backends.
 *
 * <p>
 * Spring Boot already auto-configures health indicators for the
 * datasource, R2DBC, Redis, and message brokers; this package adds the
 * contributors for backends the framework owns and the platform cannot
 * see — starting with the transactional event outbox. Each contributor
 * is intended for the Actuator <strong>readiness</strong> group so a
 * stalled framework backend removes the instance from traffic without
 * triggering a liveness restart.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.health;

import org.jspecify.annotations.NullMarked;
