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
 * Resolved multi-tenancy capability for a single generated entity.
 *
 * <p>
 * {@link #enabled()} reflects the presence of {@code @TenantScoped};
 * {@link #strategy()} carries the requested isolation strategy. A
 * persistence backend emits its tenant-discriminator field only when
 * {@link #emitsDiscriminatorColumn()} is {@code true} — that is, when
 * the entity is tenant-scoped <em>and</em> uses {@link
 * TenantStrategyKind#ROW_LEVEL}. Under {@link TenantStrategyKind#SCHEMA}
 * isolation is achieved by connection routing, so no column is emitted.
 * </p>
 *
 * {@snippet :
 *
 * TenantScope scope = TenantScope.of(true, TenantStrategyKind.ROW_LEVEL);
 *
 * if (scope.emitsDiscriminatorColumn()) {
 *
 *     // emit the backend's tenant-id field
 * }
 * }
 *
 * @param  enabled  whether the entity carries {@code @TenantScoped}
 * @param  strategy the requested isolation strategy
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
public record TenantScope(boolean enabled, TenantStrategyKind strategy) {

    /** The non-tenant-scoped default — single-tenant baseline. */
    public static final TenantScope NONE = new TenantScope(false, TenantStrategyKind.ROW_LEVEL);

    /**
     * Creates a tenant scope with the given flag and strategy.
     *
     * @param  enabled  whether the entity is tenant-scoped
     * @param  strategy the requested isolation strategy
     * @return          the resolved scope
     */
    public static TenantScope of(final boolean enabled, final TenantStrategyKind strategy) {

        return new TenantScope(enabled, strategy);
    }

    /**
     * Returns whether the backend should emit a tenant-discriminator
     * column for this entity.
     *
     * <p>
     * True only when the entity is tenant-scoped and isolated at the
     * row level; schema-per-tenant isolation needs no column.
     * </p>
     *
     * @return {@code true} when a discriminator column is required.
     */
    public boolean emitsDiscriminatorColumn() {

        return enabled && strategy == TenantStrategyKind.ROW_LEVEL;
    }
}
