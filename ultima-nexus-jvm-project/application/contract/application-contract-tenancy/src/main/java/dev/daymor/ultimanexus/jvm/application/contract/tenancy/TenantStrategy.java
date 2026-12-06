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

package dev.daymor.ultimanexus.jvm.application.contract.tenancy;

/**
 * The isolation strategy a multi-tenant entity uses to separate one
 * tenant's data from another.
 *
 * <p>
 * Selected per entity through {@code @TenantScoped(strategy = ...)} and
 * resolved by the generator. The runtime tenant-resolution machinery
 * ({@link TenantContext}, {@link TenantIdentifierResolver}) is identical
 * for both strategies — only the persistence wiring differs, so the
 * strategy is carried here as a vendor-neutral value the infrastructure
 * layer maps onto the concrete Hibernate mechanism.
 * </p>
 *
 * {@snippet :
 * TenantStrategy strategy = TenantStrategy.ROW_LEVEL;
 *
 * if (strategy == TenantStrategy.SCHEMA) {
 *
 *     // route the connection to the tenant's schema
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantContext
 * @since  0.9.0
 */
public enum TenantStrategy {

    /**
     * Row-level (discriminator) isolation: every tenant's rows live in
     * the same tables, distinguished by a tenant-id column the
     * persistence layer filters on automatically.
     */
    ROW_LEVEL,

    /**
     * Schema-per-tenant isolation: each tenant's data lives in a
     * dedicated database schema, selected by routing the connection at
     * request time.
     */
    SCHEMA
}
