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

package dev.daymor.ultimanexus.jvm.infrastructure.jooq;

import java.util.Objects;

import org.jooq.Condition;
import org.jooq.Configuration;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.impl.DSL;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;

/**
 * States the tenant of the current unit of work in every jOOQ statement on a tenant-scoped table.
 *
 * <p>
 * The open-source jOOQ edition has no tenant filter of its own (its row-level policies are a commercial
 * feature), so a generated adapter of a {@code @TenantScoped} entity adds the tenant explicitly: every
 * {@code WHERE} it renders carries {@link #condition(Field)}, every insert writes {@link #tenant()}, and its
 * {@link JooqQueryExecutor} is {@linkplain JooqQueryExecutor#confinedTo(JooqTenancy, Field) confined} the same
 * way. The tenant is read when the statement is built, from the context the request resolved — never from the
 * row a caller hands in.
 * </p>
 *
 * <p>
 * It fails closed: with no tenant bound, building the condition throws {@code TenantRequiredException}, so a
 * statement is never run without the predicate.
 * </p>
 *
 * {@snippet :
 *
 * JooqTenancy tenancy = JooqTenancy.of(tenantContext);
 *
 * Optional<NoteEntity> mine = dsl.selectFrom(Tables.NOTE)
 *     .where(Tables.NOTE.ID.eq(id).and(tenancy.condition(Tables.NOTE.TENANT_ID)))
 *     .fetchOptionalInto(NoteEntity.class);
 * }
 *
 * @author Malcolm Rozé
 * @see    JooqQueryExecutor
 * @since  0.9.0
 */
public final class JooqTenancy {

    /** The name of the tenant holder argument. */
    private static final String TENANT_CONTEXT = "tenantContext";

    /** The tenant holder of the current unit of work. */
    private final TenantContext tenantContext;

    /** Whether the tenant's rows live in a schema of their own, so no statement carries a tenant predicate. */
    private final boolean schemaRouted;

    private JooqTenancy(final TenantContext context, final boolean schema) {

        this.tenantContext = context;
        this.schemaRouted = schema;
    }

    /**
     * Returns the tenancy confining tenant-scoped rows to the tenant bound to the given holder.
     *
     * @param  tenantContext the tenant holder of the current unit of work.
     * @return               the tenancy.
     */
    public static JooqTenancy of(final TenantContext tenantContext) {

        return new JooqTenancy(Objects.requireNonNull(tenantContext, TENANT_CONTEXT), false);
    }

    /**
     * Returns the tenancy of an adapter whose tenant's rows live in the tenant's own schema.
     *
     * <p>
     * The schema strategy states no tenant predicate: the connection a statement runs on is routed to the tenant's
     * schema by the {@code TenantSchemaDataSource}, so every statement already reaches only that tenant's tables.
     * What this tenancy adds is the fail-closed rule, through {@link #confine(DSLContext)}: with no tenant bound, a
     * statement is refused with {@code TenantRequiredException} when it asks for its connection, instead of running
     * on the default schema.
     * </p>
     *
     * {@snippet :
     *
     * DSLContext confined = JooqTenancy.schema(tenantContext).confine(dsl);
     * }
     *
     * @param  tenantContext the tenant holder of the current unit of work.
     * @return               the tenancy requiring a tenant for every statement.
     */
    public static JooqTenancy schema(final TenantContext tenantContext) {

        return new JooqTenancy(Objects.requireNonNull(tenantContext, TENANT_CONTEXT), true);
    }

    /**
     * Returns the context an adapter runs its statements through.
     *
     * <p>
     * Under the schema strategy it is the given context with a connection provider that refuses to lend a
     * connection while no tenant is bound; under the row-level strategy it is the context unchanged, because
     * every statement states its tenant predicate itself.
     * </p>
     *
     * @param  dsl the injected context.
     * @return     the context the adapter's statements run through.
     */
    public DSLContext confine(final DSLContext dsl) {

        Objects.requireNonNull(dsl, "dsl");

        if (!schemaRouted) {

            return dsl;
        }
        final Configuration configuration = dsl.configuration();
        return configuration.derive(new TenantRequiredConnections(configuration.connectionProvider(), tenantContext))
            .dsl();
    }

    /**
     * Returns the condition selecting the current tenant's rows.
     *
     * @param  tenantColumn the table's tenant column.
     * @return              {@code tenant_id = ?} bound to the current tenant.
     */
    public Condition condition(final Field<String> tenantColumn) {

        return Objects.requireNonNull(tenantColumn, "tenantColumn").eq(DSL.val(tenant(), tenantColumn));
    }

    /**
     * Returns the current tenant, the value an insert writes into the tenant column.
     *
     * @return the current tenant, never blank.
     */
    public String tenant() {

        return tenantContext.requireTenantId();
    }
}
