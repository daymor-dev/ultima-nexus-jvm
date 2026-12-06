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

package dev.daymor.ultimanexus.jvm.processor.common.tenancy;

/**
 * The multi-tenancy isolation strategy requested by a
 * {@code @TenantScoped} entity, in vendor-neutral terms.
 *
 * <p>
 * {@link #ROW_LEVEL} keeps every tenant's rows in the same physical
 * tables, distinguished by a tenant-discriminator column the backend
 * emits and filters on. {@link #SCHEMA} routes each tenant to its own
 * database schema; the discriminator column is then unnecessary and the
 * isolation is handled entirely by connection routing.
 * </p>
 *
 * {@snippet :
 *
 * TenantStrategyKind strategy = TenantScope.of(true, TenantStrategyKind.ROW_LEVEL).strategy();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum TenantStrategyKind {

    /**
     * Discriminator-column tenancy — all tenants share the same
     * tables and the backend emits a tenant-id column it filters on.
     */
    ROW_LEVEL,

    /**
     * Schema-per-tenant tenancy — each tenant is routed to its own
     * database schema, so no discriminator column is emitted.
     */
    SCHEMA;

    /**
     * Returns the strategy matching {@code name}, falling back to
     * {@link #ROW_LEVEL} when the name is blank or unrecognised.
     *
     * <p>
     * The annotation member is a free-form string, so an unknown
     * value resolves to the safe default rather than failing the
     * build; the surrounding processor reports the misuse where it
     * can act on the type element.
     * </p>
     *
     * @param  name The raw strategy name from the annotation.
     * @return      the matching strategy, or {@link #ROW_LEVEL}.
     */
    public static TenantStrategyKind fromName(final String name) {

        for (final TenantStrategyKind kind: values()) {

            if (kind.name().equalsIgnoreCase(name)) {

                return kind;
            }
        }
        return ROW_LEVEL;
    }
}
