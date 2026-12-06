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
 * Reactive tenant propagation.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.reactive.ReactiveTenantFilter}
 * resolves the tenant once at the edge of a reactive request and binds
 * it into the Reactor context, and
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.reactive.TenantThreadLocalAccessor}
 * restores it into the thread-confined
 * {@link dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext}
 * around each operator.
 * </p>
 *
 * <p>
 * Together they close a gap that would otherwise be silent: the tenant
 * seam is thread-confined, but a reactive request hops threads, so
 * without this every tenant-scoped behaviour — feature flags, cache
 * keys, persistence filters, observability tags — would read no tenant
 * at all on the reactive stack and quietly widen whatever the tenant was
 * meant to narrow.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.reactive;

import org.jspecify.annotations.NullMarked;
