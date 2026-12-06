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

import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.schema.BusinessKeyConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Refuses a business key on a stack that holds no rows to look it up in.
 *
 * <p>
 * The lookup a business key promises is generated on every relational store: by Hibernate's natural id on JPA, and by
 * a keyed select joined to the owner scope, the soft-delete visibility and the tenant on JDBC, jOOQ and R2DBC, blocking
 * and reactive alike. What has no table to select from has no lookup to generate: an entity whose output is
 * messaging, an HTTP client or an AI model, which keeps no row of its own, and a JPA entity under a reactive
 * controller, whose adapter is blocking and which the reactive stack cannot call. A key declared there is refused
 * rather than left silently ignored. The transport that serves the entity is never a reason to refuse it: REST,
 * GraphQL, gRPC, the command line and messaging, blocking and reactive, all read through the same lookup.
 * </p>
 *
 * {@snippet :
 *
 * boolean ok
 *     = BusinessKeyLookupPrecondition.check(detections.businessKeyConfig(), metadata.adapterPlan(), type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class BusinessKeyLookupPrecondition {

    /** The refusal of an entity that keeps no row. */
    private static final String NO_ROW = "@BusinessKey looks a row up by its key, and this entity keeps none: it is "
        + "served by a messaging output, an HTTP client or an AI model, with no table to select from. Put the entity "
        + "on a relational store (@PersistJpa, @PersistJdbc, @PersistJooq or @PersistR2dbc), or drop the annotation.";

    /** The refusal of a JPA entity under a reactive controller. */
    private static final String JPA_REACTIVE = "@BusinessKey on a JPA entity served by a reactive controller cannot be "
        + "looked up: the JPA adapter is blocking and the reactive stack reads through R2DBC. Persist the entity with "
        + "@PersistR2dbc, or expose it through a blocking controller.";

    private BusinessKeyLookupPrecondition() {

        // Not instantiable
    }

    /**
     * Verifies that a declared business key sits on a store the lookup is generated for.
     *
     * @param  businessKey the declared business key.
     * @param  adapterPlan the entity's resolved adapters.
     * @param  origin      the declaration, diagnostics are anchored on it.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code true} when no business key is declared or the stack generates its lookup.
     */
    static boolean check(
        final BusinessKeyConfig businessKey, final AdapterPlan adapterPlan, final SourceElement origin,
        final SourceEnvironment environment) {

        boolean honoured = true;

        if (businessKey.fieldNames().isEmpty()) {

            return honoured;
        }

        if (adapterPlan.hasRelationalStore()) {

            honoured = !(adapterPlan.isReactive() && adapterPlan.hasJpaOutput() && !adapterPlan.hasR2dbcOutput());

            if (!honoured) {

                environment.error(JPA_REACTIVE, origin);
            }
        } else {

            honoured = false;
            environment.error(NO_ROW, origin);
        }
        return honoured;
    }
}
