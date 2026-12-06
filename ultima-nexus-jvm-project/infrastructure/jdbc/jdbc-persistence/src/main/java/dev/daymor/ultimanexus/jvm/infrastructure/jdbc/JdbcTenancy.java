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

package dev.daymor.ultimanexus.jvm.infrastructure.jdbc;

import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.mapping.RelationalPersistentProperty;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.SqlIdentifiers;

/**
 * Confines the rows of a tenant-scoped Spring Data JDBC entity to the tenant of the current unit of work.
 *
 * <p>
 * Spring Data JDBC has no tenant filter of its own, so the framework states the tenant in every statement it
 * runs on a tenant-scoped entity: the entity's {@link JdbcTenantColumn} property is compared with the tenant
 * the request resolved ({@link TenantContext#requireTenantId()}), written on insert, and never written again.
 * Two forms carry it:
 * </p>
 * <ul>
 * <li>{@link #confine(JdbcAggregateOperations)} wraps the aggregate operations a generated adapter and its
 * runtime helpers read and write through, so every lookup, page, count, existence check, insert, update and
 * delete of a marked entity is confined, by id as well as by query;</li>
 * <li>{@link #restrict(JdbcFilterSql, RelationalPersistentEntity)} narrows the statements the runtime renders
 * itself (aggregates, row locks, soft-delete transitions), which bypass the aggregate operations.</li>
 * </ul>
 *
 * <p>
 * Both fail closed. With no tenant bound, a statement on a marked entity throws
 * {@code TenantRequiredException} instead of running without the predicate; and {@link #none()}, the
 * tenancy of an adapter whose entity is not tenant-scoped, refuses a marked entity outright rather than
 * reading every tenant's rows. An entity without the marker is untouched by either.
 * </p>
 *
 * {@snippet :
 *
 * JdbcTenancy tenancy = JdbcTenancy.of(tenantContext);
 *
 * JdbcAggregateOperations confined = tenancy.confine(template);
 *
 * Optional<TicketEntity> mine = Optional.ofNullable(confined.findById(id, TicketEntity.class));
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcTenantColumn
 * @since  0.9.0
 */
public final class JdbcTenancy {

    /** The name of the tenant holder argument. */
    private static final String TENANT_CONTEXT = "tenantContext";

    /** The name of the operations argument. */
    private static final String OPERATIONS = "operations";

    /** The tenancy of an entity that is not tenant-scoped. */
    private static final JdbcTenancy UNSCOPED = new JdbcTenancy(null, false);

    /** The tenant holder of the current unit of work, {@code null} for {@link #none()}. */
    private final @Nullable TenantContext tenantContext;

    /** Whether the tenant's rows live in a schema of their own, so no statement carries a tenant predicate. */
    private final boolean schemaRouted;

    private JdbcTenancy(final @Nullable TenantContext context, final boolean schema) {

        this.tenantContext = context;
        this.schemaRouted = schema;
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
    public static JdbcTenancy none() {

        return UNSCOPED;
    }

    /**
     * Returns the tenancy confining tenant-scoped rows to the tenant bound to the given holder.
     *
     * @param  tenantContext the tenant holder of the current unit of work.
     * @return               the tenancy.
     */
    public static JdbcTenancy of(final TenantContext tenantContext) {

        return new JdbcTenancy(Objects.requireNonNull(tenantContext, TENANT_CONTEXT), false);
    }

    /**
     * Returns the tenancy of an adapter whose tenant's rows live in the tenant's own schema.
     *
     * <p>
     * The schema strategy states no tenant predicate: the connection the statement runs on is routed to the
     * tenant's schema by the {@code TenantSchemaDataSource}, so every statement already reaches only that tenant's
     * tables. What this tenancy adds is the fail-closed rule: with no tenant bound, every statement the confined
     * operations run, and every one the runtime helpers render, is refused with {@code TenantRequiredException}
     * instead of running on the default schema.
     * </p>
     *
     * {@snippet :
     *
     * JdbcTenancy tenancy = JdbcTenancy.schema(tenantContext);
     *
     * JdbcAggregateOperations confined = tenancy.confine(template);
     * }
     *
     * @param  tenantContext the tenant holder of the current unit of work.
     * @return               the tenancy requiring a tenant for every statement.
     */
    public static JdbcTenancy schema(final TenantContext tenantContext) {

        return new JdbcTenancy(Objects.requireNonNull(tenantContext, TENANT_CONTEXT), true);
    }

    /**
     * Wraps the aggregate operations so every statement on a tenant-scoped entity is confined to the current
     * tenant.
     *
     * <p>
     * The tenancy of an entity that is not tenant-scoped returns the operations unchanged; operations already
     * confined are not wrapped twice.
     * </p>
     *
     * {@snippet :
     *
     * JdbcAggregateOperations confined = JdbcTenancy.of(tenantContext).confine(template);
     * }
     *
     * @param  operations the aggregate operations to confine.
     * @return            the confined operations.
     */
    public JdbcAggregateOperations confine(final JdbcAggregateOperations operations) {

        Objects.requireNonNull(operations, OPERATIONS);

        if (tenantContext == null || operations instanceof TenantConfinedJdbcOperations) {

            return operations;
        }

        if (schemaRouted) {

            return TenantRequiredOperations.around(operations, JdbcAggregateOperations.class, tenantContext);
        }
        return new TenantConfinedJdbcOperations(operations, this);
    }

    /**
     * Wraps the SQL operations so that, under the schema strategy, every statement requires a tenant.
     *
     * <p>
     * Under the row-level strategy the operations are returned unchanged: the runtime helpers state the tenant
     * predicate themselves.
     * </p>
     *
     * @param  operations the named-parameter operations a runtime helper renders its statements through.
     * @return            the operations refusing a statement when no tenant is bound, or the same operations.
     */
    public NamedParameterJdbcOperations confine(final NamedParameterJdbcOperations operations) {

        Objects.requireNonNull(operations, OPERATIONS);

        if (tenantContext == null || !schemaRouted) {

            return operations;
        }
        return TenantRequiredOperations.around(operations, NamedParameterJdbcOperations.class, tenantContext);
    }

    /**
     * Returns whether the entity's rows belong to a tenant.
     *
     * @param  mapped the mapped entity.
     * @return        {@code true} when the entity carries a {@link JdbcTenantColumn} property.
     */
    boolean scoped(final RelationalPersistentEntity<?> mapped) {

        return mapped.getPersistentProperty(JdbcTenantColumn.class) != null;
    }

    /**
     * Returns the criteria selecting the current tenant's rows of the entity.
     *
     * @param  mapped the mapped entity.
     * @return        the tenant criteria, {@link Criteria#empty()} for an entity that is not tenant-scoped.
     */
    Criteria criteria(final RelationalPersistentEntity<?> mapped) {

        final RelationalPersistentProperty property = mapped.getPersistentProperty(JdbcTenantColumn.class);

        if (property == null) {

            return Criteria.empty();
        }
        return Criteria.where(property.getName()).is(tenant(mapped));
    }

    /**
     * Narrows a statement the runtime renders itself to the current tenant's rows.
     *
     * @param  rendered the statement's rendered filter.
     * @param  mapped   the entity the statement addresses.
     * @return          the narrowed fragment, unchanged for an entity that is not tenant-scoped.
     */
    JdbcFilterSql restrict(final JdbcFilterSql rendered, final RelationalPersistentEntity<?> mapped) {

        if (schemaRouted) {

            tenant(mapped);
            return rendered;
        }
        final RelationalPersistentProperty property = mapped.getPersistentProperty(JdbcTenantColumn.class);

        if (property == null) {

            return rendered;
        }
        return rendered.tenantOnly(SqlIdentifiers.quoted(property.getColumnName().getReference()), tenant(mapped));
    }

    /**
     * Writes the current tenant into a row about to be inserted.
     *
     * <p>
     * The row is changed in place: the generated entity of a tenant-scoped type keeps its tenant in a mutable
     * field the model never sees. An immutable entity cannot be stamped, and is refused rather than inserted
     * without its tenant.
     * </p>
     *
     * @param  <T>        the entity type.
     * @param  operations the aggregate operations whose converter reaches the property.
     * @param  entity     the row to insert.
     * @return            the same row, now carrying the current tenant.
     */
    <T> T stamp(final JdbcAggregateOperations operations, final T entity) {

        final RelationalPersistentEntity<?> mapped
            = operations.getConverter().getMappingContext().getRequiredPersistentEntity(entity.getClass());
        final RelationalPersistentProperty property = mapped.getPersistentProperty(JdbcTenantColumn.class);

        if (property != null) {

            write(operations, mapped, entity, property, tenant(mapped));
        }
        return entity;
    }

    private static <S> void write(
        final JdbcAggregateOperations operations, final RelationalPersistentEntity<S> mapped, final Object entity,
        final RelationalPersistentProperty property, final String tenant) {

        final S row = mapped.getType().cast(entity);
        operations.getConverter().getPropertyAccessor(mapped, row).setProperty(property, tenant);

        if (!tenant.equals(mapped.getPropertyAccessor(row).getProperty(property))) {

            throw new IllegalStateException(mapped.getType().getSimpleName()
                + " is tenant-scoped and immutable: its tenant cannot be written into the row being inserted");
        }
    }

    // The tenant comes from the context alone: never from the row a caller hands in, so a body naming another
    // tenant cannot move a row. With no context at all the adapter was generated for an entity that is not
    // tenant-scoped, and running its statement on a tenant-scoped one would span every tenant.
    private String tenant(final RelationalPersistentEntity<?> mapped) {

        if (tenantContext == null) {

            throw new IllegalStateException(mapped.getType().getSimpleName()
                + " is tenant-scoped, but it is reached through operations that confine no tenant");
        }
        return tenantContext.requireTenantId();
    }
}
