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

package dev.daymor.ultimanexus.jvm.processor.java.spring.schedule;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * Centralised {@link ClassName} constants for the types emitted into a
 * generated schedule registrar.
 *
 * <p>
 * Mirrors the {@code SpringExportClassNames} convention: the registrar
 * generator references these constants rather than inlining
 * {@code ClassName.get(package, name)} string pairs.
 * </p>
 *
 * {@snippet :
 * builder.addSuperinterface(SpringScheduleClassNames.INITIALIZING_BEAN);
 * }
 *
 * @author Malcolm Rozé
 * @see    "dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort"
 * @since  0.9.0
 */
@Internal
@SuppressWarnings("PMD.DataClass")
public final class SpringScheduleClassNames {

    /** {@code ScheduledTaskPort} — the vendor-neutral scheduling seam. */
    public static final ClassName SCHEDULED_TASK_PORT = ClassName.get(Packages.SCHEDULE, "ScheduledTaskPort");

    /** {@code ScheduleDefinition} — the neutral cadence declaration. */
    public static final ClassName SCHEDULE_DEFINITION = ClassName.get(Packages.SCHEDULE, "ScheduleDefinition");

    /** {@code FilterRequest} — the match-all filter a bulk schedule runs over. */
    public static final ClassName FILTER_REQUEST = ClassName.get(Packages.FILTER, "FilterRequest");

    /** {@code Configuration} — the registrar's stereotype. */
    public static final ClassName CONFIGURATION = ClassName.get(Packages.SPRING_CONTEXT_ANNOTATION, "Configuration");

    /** {@code InitializingBean} — registers the schedules once the context is wired. */
    public static final ClassName INITIALIZING_BEAN = ClassName.get(Packages.SPRING_BEANS_FACTORY, "InitializingBean");

    /** {@code ExpiryTarget} — the table and columns a purge works on. */
    public static final ClassName EXPIRY_TARGET = ClassName.get(Packages.SCHEDULE, "ExpiryTarget");

    /** {@code SpentColumn} — the column marking a row spent before it expires. */
    public static final ClassName SPENT_COLUMN = ClassName.get(Packages.SCHEDULE, "SpentColumn");

    /** {@code ChildlessTarget} — the parent table of a childless purge and its children. */
    public static final ClassName CHILDLESS_TARGET = ClassName.get(Packages.SCHEDULE, "ChildlessTarget");

    /** {@code ChildlessTarget.Child} — a child table and the column pointing at the parent. */
    public static final ClassName CHILDLESS_CHILD = CHILDLESS_TARGET.nestedClass("Child");

    /** {@code ExpiryColumn} — the temporal type of the expiry column. */
    public static final ClassName EXPIRY_COLUMN = ClassName.get(Packages.SCHEDULE, "ExpiryColumn");

    /** {@code ExpiryPolicy} — the retention and the bounds of a purge. */
    public static final ClassName EXPIRY_POLICY = ClassName.get(Packages.SCHEDULE, "ExpiryPolicy");

    /** {@code ExpiryPolicies} — resolves the policy a named purge runs with. */
    public static final ClassName EXPIRY_POLICIES = ClassName.get(Packages.SCHEDULE, "ExpiryPolicies");

    /** {@code JdbcExpiryPurger} — the blocking purge. */
    public static final ClassName JDBC_EXPIRY_PURGER = ClassName.get(Packages.JDBC_EXPIRY, "JdbcExpiryPurger");

    /** {@code R2dbcExpiryPurger} — the reactive purge. */
    public static final ClassName R2DBC_EXPIRY_PURGER = ClassName.get(Packages.R2DBC_EXPIRY, "R2dbcExpiryPurger");

    /** {@code JdbcClient} — the client the blocking purge runs on. */
    public static final ClassName JDBC_CLIENT = ClassName.get("org.springframework.jdbc.core.simple", "JdbcClient");

    /** {@code DatabaseClient} — the client the reactive purge runs on. */
    public static final ClassName DATABASE_CLIENT = ClassName.get("org.springframework.r2dbc.core", "DatabaseClient");

    /** {@code TenantScheduledTasks} — runs a task over tenant-scoped rows once per tenant. */
    public static final ClassName TENANT_SCHEDULED_TASKS = ClassName.get(Packages.TENANCY, "TenantScheduledTasks");

    /** The runner running a reactive task once per tenant, each run carrying its tenant. */
    public static final ClassName REACTIVE_TENANT_TASKS
        = ClassName.get(Packages.TENANCY, "ReactiveTenantScheduledTasks");

    /** {@code ObjectProvider} — resolves the optional policy resolver. */
    public static final ClassName OBJECT_PROVIDER = ClassName.get(Packages.SPRING_BEANS_FACTORY, "ObjectProvider");

    private SpringScheduleClassNames() {

        // Not instantiable
    }

    /**
     * Package-name constants used by the outer class fields.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    static final class Packages {

        /** The application-layer scheduling contract package. */
        static final String SCHEDULE = "dev.daymor.ultimanexus.jvm.application.contract.schedule";

        /** The application-layer tenancy contract package. */
        static final String TENANCY = "dev.daymor.ultimanexus.jvm.application.contract.tenancy";

        /** The blocking expiry runtime package. */
        static final String JDBC_EXPIRY = "dev.daymor.ultimanexus.jvm.infrastructure.jdbc.expiry";

        /** The reactive expiry runtime package. */
        static final String R2DBC_EXPIRY = "dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.expiry";

        /** The application-layer filter contract package. */
        static final String FILTER = "dev.daymor.ultimanexus.jvm.application.contract.filter";

        /** The Spring context annotation package. */
        static final String SPRING_CONTEXT_ANNOTATION = "org.springframework.context.annotation";

        /** The Spring beans factory package. */
        static final String SPRING_BEANS_FACTORY = "org.springframework.beans.factory";

        private Packages() {

            // Not instantiable
        }
    }
}
