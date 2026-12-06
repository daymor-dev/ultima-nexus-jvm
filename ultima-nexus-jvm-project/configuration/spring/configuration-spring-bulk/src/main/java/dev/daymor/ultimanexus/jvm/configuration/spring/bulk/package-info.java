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
 * Spring Boot auto-configuration for the bulk and filtered-write
 * surface.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.configuration.spring.bulk.BulkAutoConfig}
 * binds
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkProperties}
 * from {@code ultima-nexus.bulk.*} application properties and
 * registers the cross-cutting helpers
 * ({@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkPreferHeaderParser},
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkSafetyValidator},
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkResponseEncoder},
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkRequestParser})
 * plus the runtime executor
 * ({@link dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk.SpringBulkTransactionExecutor})
 * that the generated service injects and exposes to the
 * interface-based service mixins through its
 * {@code getBulkTransactionExecutor()} accessor.
 * The shared transaction-aware {@link jakarta.persistence.EntityManager}
 * proxy used as the per-item flush target is also created here. The
 * bulk idempotency filter shares the framework's single
 * {@code IdempotencyStore} bean, so the durable backend
 * (in-memory, Redis, or database) is chosen once, framework-wide,
 * through {@code ultima-nexus.idempotency.store}.
 * </p>
 *
 * <p>
 * The {@code BulkIdempotencyInterceptor} captures every body-driven
 * bulk request that carries an {@code Idempotency-Key} header; on a
 * subsequent replay it returns the cached response straight from the
 * hook, skipping the controller. Successful (2xx / 207) responses
 * are stored back into the hook through a {@code ResponseBodyAdvice}
 * that snapshots the serialized JSON bytes before they leave the
 * dispatcher; cached responses always carry
 * {@code Cache-Control: no-store} so intermediaries do not re-serve
 * stale per-key responses.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.bulk;

import org.jspecify.annotations.NullMarked;
