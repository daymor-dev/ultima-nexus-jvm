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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Refuses {@code @TenantScoped} on every entity whose rows the framework cannot confine to the caller's tenant.
 *
 * <p>
 * Four stores confine tenant rows. JPA through Hibernate's multi-tenancy support: the {@code @TenantId}
 * discriminator column Hibernate fills and filters under the row-level strategy, or the tenant's own schema its
 * connection provider selects under the schema strategy. Spring Data JDBC, jOOQ and R2DBC under the row-level
 * strategy: the generated adapter writes the request's tenant into the {@code tenant_id} column on insert and states
 * it in every statement it runs, failing closed when no tenant is bound (the R2DBC adapter reads the tenant from the
 * Reactor context of the pipeline that subscribes the statement, so the reactive transports confine rows too); and
 * under the schema strategy: the tenancy runtime routes every connection to the tenant's own schema, and the
 * generated adapter refuses a statement while no tenant is bound.
 * </p>
 *
 * <p>
 * Everything else is refused, because the scope would be accepted and never applied: an entity that keeps no rows
 * in any of the four stores, such as one reached only over HTTP or by messaging. A refusal names what cannot confine
 * the rows and the declaration that can.
 * </p>
 *
 * {@snippet :
 *
 * boolean ok = TenantScopePrecondition.check(metadata, type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveCapabilityPrecondition
 * @since  0.9.0
 */
public final class TenantScopePrecondition {

    /** What every refusal says confines tenant rows. */
    private static final String SUPPORTED_PATH = "tenant rows are confined by JPA (Hibernate's @TenantId "
        + "discriminator under ROW_LEVEL, the tenant's own schema under SCHEMA) and by Spring Data JDBC, jOOQ and "
        + "R2DBC (the generated adapter states the tenant_id column in every statement under ROW_LEVEL, and runs on "
        + "the connection routed to the tenant's own schema under SCHEMA)";

    /** The consequence every refusal names. */
    private static final String CONSEQUENCE
        = "the scope would be accepted and never applied, so every read would silently span tenants";

    /** The remedy every refusal ends with. */
    private static final String REMEDY = "Persist the entity through JPA (@PersistJpa, or no @Persist* annotation), "
        + "Spring Data JDBC (@PersistJdbc), jOOQ (@PersistJooq) or R2DBC (@PersistR2dbc), or remove @TenantScoped.";

    /** The separator between a refusal's reason and its consequence. */
    private static final String DASH = " — ";

    private TenantScopePrecondition() {

        // Not instantiable
    }

    /**
     * Verifies that a tenant-scoped entity persists through a store that confines its rows by tenant.
     *
     * {@snippet :
     *
     * boolean ok = TenantScopePrecondition.check(metadata, type, environment);
     * }
     *
     * @param  metadata    the entity's resolved metadata: its adapter plan and
     *                     tenant scope.
     * @param  origin      the declaration to anchor the diagnostic on.
     * @param  environment the environment the diagnostic is reported through.
     * @return             {@code true} when the entity is not tenant-scoped or its
     *                     store confines the rows; {@code false} when it was refused.
     */
    public static
        boolean check(final EntityMetadata metadata, final SourceElement origin, final SourceEnvironment environment) {

        return check(metadata.adapterPlan(), metadata.tenantScope(), origin, environment);
    }

    /**
     * Verifies that a tenant-scoped entity persists through a store that confines its rows by tenant.
     *
     * <p>
     * The check is inert, and returns {@code true}, for an entity that is not
     * tenant-scoped.
     * </p>
     *
     * {@snippet :
     *
     * boolean ok = TenantScopePrecondition.check(adapterPlan, tenantScope, type, environment);
     * }
     *
     * @param  adapterPlan the entity's resolved adapter plan.
     * @param  tenantScope the entity's resolved tenant scope.
     * @param  origin      the declaration to anchor the diagnostic on.
     * @param  environment the environment the diagnostic is reported through.
     * @return             {@code true} when the entity is not tenant-scoped or its
     *                     store confines the rows; {@code false} when it was refused.
     */
    public static boolean check(
        final AdapterPlan adapterPlan, final TenantScope tenantScope, final SourceElement origin,
        final SourceEnvironment environment) {

        if (!tenantScope.enabled()) {

            return true;
        }
        final Optional<String> refusal = refusal(adapterPlan);
        refusal.ifPresent(message -> environment.error(message, origin));
        return refusal.isEmpty();
    }

    private static Optional<String> refusal(final AdapterPlan adapterPlan) {

        final List<String> columnStores = columnStores(adapterPlan);
        final String message;

        if (keepsNoRelationalRows(adapterPlan, columnStores)) {

            message = "@TenantScoped cannot be applied to an entity without a relational store (its outputs: "
                + outputNames(adapterPlan)
                + "): "
                + SUPPORTED_PATH
                + ", and the entity keeps no rows any of them holds"
                + DASH
                + CONSEQUENCE
                + ". "
                + REMEDY;
        } else {

            message = "";
        }
        return Optional.of(message).filter(refused -> !refused.isEmpty());
    }

    private static boolean keepsNoRelationalRows(final AdapterPlan adapterPlan, final List<String> columnStores) {

        return columnStores.isEmpty() && !adapterPlan.hasJpaOutput();
    }

    private static List<String> columnStores(final AdapterPlan adapterPlan) {

        final List<String> stores = new ArrayList<>();

        if (adapterPlan.hasJdbcOutput()) {

            stores.add("Spring Data JDBC (@PersistJdbc)");
        }

        if (adapterPlan.hasJooqOutput()) {

            stores.add("jOOQ (@PersistJooq)");
        }

        if (adapterPlan.hasR2dbcOutput()) {

            stores.add("R2DBC (@PersistR2dbc)");
        }
        return List.copyOf(stores);
    }

    private static String outputNames(final AdapterPlan adapterPlan) {

        if (adapterPlan.outputs().isEmpty()) {

            return "none";
        }
        return adapterPlan.outputs()
            .stream()
            .map(kind -> kind.name().toLowerCase(Locale.ROOT))
            .collect(Collectors.joining(", "));
    }
}
