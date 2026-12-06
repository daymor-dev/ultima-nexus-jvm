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
 * Spring runtime for row-level and schema-per-tenant multi-tenancy.
 *
 * <p>
 * Implements the vendor-neutral tenancy contracts: a thread-local
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.ThreadLocalTenantContext},
 * the {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.TenantFilter}
 * that resolves and binds the request's tenant from a header, the
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.ClaimTenantFilter}
 * that binds the tenant of the authenticated caller's token, each onto the
 * context and the logging MDC, the Hibernate
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.TenantContextIdentifierResolver}
 * that scopes persistence to the current tenant, and the
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.TenantContextAccessorAdapter}
 * that activates tenant-scoped cache isolation through the existing
 * cache SPI.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy;

import org.jspecify.annotations.NullMarked;
