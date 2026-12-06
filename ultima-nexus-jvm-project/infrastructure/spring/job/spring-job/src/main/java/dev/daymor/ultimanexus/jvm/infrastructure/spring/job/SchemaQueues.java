/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.job;

import java.util.Locale;

import org.jspecify.annotations.Nullable;
import org.springframework.core.env.Environment;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantRuns;

/**
 * Decides whether a job worker polls one queue or one queue per tenant.
 *
 * <p>
 * Under the schema-per-tenant strategy ({@code ultima-nexus.tenancy.strategy = SCHEMA}) every tenant's schema holds
 * a queue of its own, and the queue a statement reaches is the one of the tenant bound when it runs. A worker that
 * polled with no tenant bound would read the default schema's queue alone and never see a job a tenant enqueued, so
 * the worker needs the application's tenants and the application refuses to start without them instead of leaving the
 * jobs of every tenant unrun.
 * </p>
 *
 * {@snippet :
 *
 * TenantRuns runs = SchemaQueues.of(environment, tenantRunsOrNull);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SchemaQueues {

    /** The property selecting the tenancy strategy. */
    private static final String STRATEGY_PROPERTY = "ultima-nexus.tenancy.strategy";

    /** The strategy keeping one schema per tenant. */
    private static final String SCHEMA = "SCHEMA";

    private SchemaQueues() {

        // Not instantiable
    }

    /**
     * Returns the tenants a worker polls the queues of.
     *
     * @param  environment           the application's configuration.
     * @param  tenants               the application's tenants, {@code null} when it lists none.
     * @return                       the tenants under the schema strategy, {@code null} under any other strategy.
     * @throws IllegalStateException when the schema strategy is on and the application lists no tenants.
     */
    public static @Nullable TenantRuns of(final Environment environment, final @Nullable TenantRuns tenants) {

        final String strategy = environment.getProperty(STRATEGY_PROPERTY, "");

        if (!SCHEMA.equals(strategy.toUpperCase(Locale.ROOT))) {

            return null;
        }

        if (tenants == null) {

            throw new IllegalStateException(STRATEGY_PROPERTY
                + " = SCHEMA gives every tenant a background-job queue in its own schema, and a worker polls them "
                + "one by one: publish a TenantDirectory bean listing the application's tenants.");
        }
        return tenants;
    }
}
