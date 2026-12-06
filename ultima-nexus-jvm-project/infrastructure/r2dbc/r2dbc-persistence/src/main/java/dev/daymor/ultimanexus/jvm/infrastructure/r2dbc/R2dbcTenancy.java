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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc;

import java.util.Objects;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.data.r2dbc.core.R2dbcEntityOperations;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.mapping.RelationalPersistentProperty;
import org.springframework.data.relational.core.query.Criteria;
import reactor.core.publisher.Mono;
import reactor.util.context.ContextView;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

/**
 * Confines the rows of a tenant-scoped Spring Data R2DBC entity to the tenant of the pipeline that runs the statement.
 *
 * <p>
 * Spring Data R2DBC has no tenant filter of its own, so the framework states the tenant in every statement it runs
 * on a tenant-scoped entity: the entity's {@link R2dbcTenantColumn} property is compared with the tenant the request
 * resolved, written on insert, and never written again. The tenant of a reactive pipeline is not on the thread that
 * assembles a statement but in the pipeline's context, so it is read when the statement is subscribed, never when it
 * is built: the tenant filter writes it into the context under {@link TenantPropagation#CONTEXT_KEY}, a job worker
 * and an inbound message do the same, and only a pipeline whose context names none falls back to the tenant bound to
 * the subscribing thread.
 * </p>
 *
 * <p>
 * Two isolation strategies share the fail-closed rule. Under {@link #rowLevel(TenantContext)} the statement carries
 * the tenant predicate of every entity that has a tenant column; under {@link #schema(TenantContext, Class...)} the
 * connection already selects the tenant's schema, so nothing is added to a statement and the entities named
 * are merely refused when no tenant is bound, instead of reaching the default schema. Either way a statement run
 * without a tenant fails with {@link TenantRequiredException} rather than running unconfined, and {@link #none()},
 * the tenancy of an adapter whose entity is not tenant-scoped, refuses a marked entity outright.
 * </p>
 *
 * {@snippet :
 *
 * R2dbcTenancy tenancy = R2dbcTenancy.rowLevel(tenantContext);
 *
 * R2dbcEntityOperations confined = tenancy.confine(template);
 *
 * Mono<TicketEntity> mine = confined.selectOne(Query.query(Criteria.where("id").is(id)), TicketEntity.class);
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcTenantColumn
 * @since  0.9.0
 */
public final class R2dbcTenancy {

    /** The argument name of the tenant holder. */
    private static final String TENANT_CONTEXT = "tenantContext";

    /** The tenancy of an entity that is not tenant-scoped. */
    private static final R2dbcTenancy UNSCOPED = new R2dbcTenancy(null, Set.of(), false);

    /** The tenant holder of the subscribing thread, {@code null} for {@link #none()}. */
    private final @Nullable TenantContext tenantContext;

    /** The entities a schema-per-tenant adapter refuses without a tenant; empty under row-level isolation. */
    private final Set<Class<?>> schemaScoped;

    /** Whether the isolation is schema-per-tenant. */
    private final boolean schemaPerTenant;

    private R2dbcTenancy(
        final @Nullable TenantContext context, final Set<Class<?>> schemaEntities, final boolean schema) {

        this.tenantContext = context;
        this.schemaScoped = schemaEntities;
        this.schemaPerTenant = schema;
    }

    /**
     * Returns the tenancy of an adapter whose entity is not tenant-scoped.
     *
     * <p>
     * It confines nothing, and refuses a statement on a tenant-scoped entity rather than run it unconfined.
     * </p>
     *
     * @return the tenancy confining nothing.
     */
    public static R2dbcTenancy none() {

        return UNSCOPED;
    }

    /**
     * Returns the tenancy confining tenant-scoped rows to their tenant's column under row-level isolation.
     *
     * @param  tenantContext the tenant holder of the subscribing thread, the fallback of a pipeline whose context
     *                       names no tenant.
     * @return               the tenancy.
     */
    public static R2dbcTenancy rowLevel(final TenantContext tenantContext) {

        return new R2dbcTenancy(Objects.requireNonNull(tenantContext, TENANT_CONTEXT), Set.of(), false);
    }

    /**
     * Returns the tenancy of an adapter whose entities live in the tenant's own schema.
     *
     * <p>
     * The connection routes the statement to the tenant's schema, so no predicate is added; the named entities are
     * refused with {@link TenantRequiredException} when no tenant is bound, never read from the default schema.
     * </p>
     *
     * @param  tenantContext the tenant holder of the subscribing thread.
     * @param  entities      the entities stored in tenant schemas.
     * @return               the tenancy.
     */
    public static R2dbcTenancy schema(final TenantContext tenantContext, final Class<?>... entities) {

        return new R2dbcTenancy(Objects.requireNonNull(tenantContext, TENANT_CONTEXT), Set.of(entities), true);
    }

    /**
     * Returns the tenancy of the operations a runtime helper was given.
     *
     * <p>
     * The helpers that render their own SQL state the tenant of the operations they run through, so a generated
     * adapter confines all of them by confining its template once.
     * </p>
     *
     * @param  operations the operations the helper runs through.
     * @return            the tenancy that confined them, {@link #none()} for operations that are not confined.
     */
    static R2dbcTenancy of(final R2dbcEntityOperations operations) {

        if (operations instanceof final TenantConfinedR2dbcOperations confined) {

            return confined.confinement();
        }
        return UNSCOPED;
    }

    /**
     * Refuses operations that would reach a tenant-scoped entity without its tenant.
     *
     * <p>
     * A runtime helper built for a tenant-scoped entity over operations that were never confined would read and
     * write every tenant's rows, so it is refused when it is built rather than when it first runs.
     * </p>
     *
     * {@snippet :
     *
     * R2dbcTenancy.requireConfined(template, TicketEntity.class);
     * }
     *
     * @param  operations            the operations the helper runs through.
     * @param  entityType            the entity the helper addresses.
     * @throws IllegalStateException when the entity carries a tenant column and the operations are not confined.
     */
    public static void requireConfined(final R2dbcEntityOperations operations, final Class<?> entityType) {

        final RelationalPersistentEntity<?> mapped
            = operations.getConverter().getMappingContext().getRequiredPersistentEntity(entityType);

        if (mapped.getPersistentProperty(R2dbcTenantColumn.class) != null
            && !(operations instanceof TenantConfinedR2dbcOperations)) {

            throw new IllegalStateException(entityType.getSimpleName()
                + " is tenant-scoped, but it is reached through operations that confine no tenant");
        }
    }

    /**
     * Wraps the entity operations so every statement on a tenant-scoped entity is confined to the pipeline's tenant.
     *
     * <p>
     * The tenancy of an entity that is not tenant-scoped returns the operations unchanged; operations already
     * confined are not wrapped twice.
     * </p>
     *
     * {@snippet :
     *
     * R2dbcEntityOperations confined = R2dbcTenancy.rowLevel(tenantContext).confine(template);
     * }
     *
     * @param  operations the entity operations to confine.
     * @return            the confined operations.
     */
    public R2dbcEntityOperations confine(final R2dbcEntityOperations operations) {

        Objects.requireNonNull(operations, "operations");

        if (tenantContext == null || operations instanceof TenantConfinedR2dbcOperations) {

            return operations;
        }
        return new TenantConfinedR2dbcOperations(operations, this);
    }

    /**
     * Returns the tenant of the pipeline the statement is subscribed in.
     *
     * <p>
     * The tenant is looked up when the returned publisher is subscribed: first in the pipeline's context, then on
     * the subscribing thread. A blank tenant counts as none.
     * </p>
     *
     * @return a publisher emitting the tenant, or failing with {@link TenantRequiredException} when none is bound.
     */
    public Mono<String> tenant() {

        return Mono.deferContextual(this::bound);
    }

    private Mono<String> bound(final ContextView pipeline) {

        final @Nullable Object carried = pipeline.getOrDefault(TenantPropagation.CONTEXT_KEY, null);
        final @Nullable String tenant;

        if (carried != null) {

            tenant = carried.toString();
        } else if (tenantContext != null) {

            tenant = tenantContext.getCurrentTenantId();
        } else {

            tenant = null;
        }

        if (tenant == null || tenant.isBlank()) {

            return Mono.error(new TenantRequiredException());
        }
        return Mono.just(tenant);
    }

    /**
     * Returns the criteria selecting the pipeline's tenant's rows of an entity.
     *
     * <p>
     * An entity this tenancy does not confine yields empty criteria without asking for a tenant, so an unscoped
     * entity is read with no tenant at all; a schema-per-tenant entity yields empty criteria too, but only once a
     * tenant is bound.
     * </p>
     *
     * @param  mapped the mapped entity.
     * @return        a publisher emitting the criteria, failing with {@link TenantRequiredException} when the entity
     *                is tenant-scoped and no tenant is bound.
     */
    Mono<Criteria> criteria(final RelationalPersistentEntity<?> mapped) {

        final @Nullable RelationalPersistentProperty property = column(mapped);

        if (property != null && !schemaPerTenant) {

            return tenant().map(tenant -> Criteria.where(property.getName()).is(tenant));
        }

        if (schemaPerTenant && schemaScoped.contains(mapped.getType())) {

            return tenant().thenReturn(Criteria.empty());
        }
        return Mono.just(Criteria.empty());
    }

    /**
     * Returns the property holding the tenant of an entity.
     *
     * @param  mapped the mapped entity.
     * @return        the property, {@code null} for an entity that is not tenant-scoped.
     */
    @Nullable
    RelationalPersistentProperty column(final RelationalPersistentEntity<?> mapped) {

        return mapped.getPersistentProperty(R2dbcTenantColumn.class);
    }

    /**
     * Returns whether the statements on the entity are confined by a tenant column.
     *
     * @param  mapped the mapped entity.
     * @return        {@code true} under row-level isolation when the entity carries the tenant column.
     */
    boolean stamps(final RelationalPersistentEntity<?> mapped) {

        return !schemaPerTenant && column(mapped) != null;
    }

    /**
     * Narrows the criteria of a statement the runtime renders itself to the pipeline's tenant.
     *
     * <p>
     * The raw SQL the runtime renders for aggregates, full-text matches and join tables bypasses the entity
     * operations, so it asks for the tenant predicate here.
     * </p>
     *
     * @param  mapped the entity the statement addresses.
     * @return        a publisher emitting the tenant's column name and value to compare, empty when the entity is not
     *                confined by a column; failing with {@link TenantRequiredException} when no tenant is bound.
     */
    Mono<TenantColumnValue> columnValue(final RelationalPersistentEntity<?> mapped) {

        final @Nullable RelationalPersistentProperty property = column(mapped);

        if (property == null || schemaPerTenant) {

            return criteria(mapped).then(Mono.empty());
        }
        return tenant().map(tenant -> new TenantColumnValue(property.getColumnName().getReference(), tenant));
    }

    /**
     * The tenant column of an entity with the tenant to compare it with.
     *
     * @param column the column name.
     * @param tenant the tenant of the pipeline.
     */
    record TenantColumnValue(String column, String tenant) {}
}
