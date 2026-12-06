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
 * Vendor-neutral persistence-behavior contracts.
 *
 * <p>
 * Exposes the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceBehavior}
 * SPI that the framework weaves around each generated output port, the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceCallable}
 * deferred-invocation type and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceOperationKind}
 * read/write axis it reasons over, and the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistencePolicy}
 * /
 * {@link dev.daymor.ultimanexus.jvm.application.contract.persistence.RetryPolicy}
 * value model an operator tunes per named policy. These behaviors — transient-
 * failure retry, read-replica routing, and port-boundary metrics — change how
 * persistence behaves without touching the use case that drives it.
 * </p>
 *
 * <p>
 * Backend-specific bindings live under
 * {@code dev.daymor.ultimanexus.jvm.infrastructure.spring.persistence} — this
 * package carries no Spring / retry-engine / datasource dependency so the same
 * application code compiles against a future Quarkus / Micronaut backend.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.persistence;

import org.jspecify.annotations.NullMarked;
