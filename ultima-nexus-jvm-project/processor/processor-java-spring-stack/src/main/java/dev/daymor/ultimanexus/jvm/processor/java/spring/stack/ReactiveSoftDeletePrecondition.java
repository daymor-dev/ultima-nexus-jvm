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

import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Rejects the soft-delete declaration a reactive entity cannot honour.
 *
 * <p>
 * Spring Data R2DBC has no soft delete, so the framework maps the {@code deleted} flag itself and the generated
 * adapter hides, restores and lists rows through it. An entity with row ownership soft-deletes too: its delete,
 * restore and trash listing take the caller's scope as an argument and narrow by owner exactly as its reads do, so
 * a caller can neither bring back nor list another subject's deleted rows.
 * </p>
 *
 * <p>
 * What is outside it is a soft-deleting entity with no reactive store. Without R2DBC there is no row to flag, so the
 * declaration would be accepted and read as honoured while a delete does whatever the store-free output does.
 * Rejecting it names the situation while the author is still looking at the annotation.
 * </p>
 *
 * {@snippet :
 *
 * boolean ok = ReactiveSoftDeletePrecondition.check(adapterPlan, flags, type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveCapabilityPrecondition
 * @since  0.9.0
 */
public final class ReactiveSoftDeletePrecondition {

    private ReactiveSoftDeletePrecondition() {

        // Not instantiable
    }

    /**
     * Verifies that a soft-deleting reactive entity is one the R2DBC adapter can soft-delete.
     *
     * <p>
     * The check is inert, and returns {@code true}, for an entity that is not reactive or does not soft-delete.
     * </p>
     *
     * @param  adapterPlan the entity's resolved adapter plan.
     * @param  flags       the entity's resolved persistence flags: whether it soft-deletes.
     * @param  origin      the declaration to anchor diagnostics on.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code true} when the declaration is supported; {@code false} when one was rejected.
     */
    public static boolean check(
        final AdapterPlan adapterPlan, final PersistenceFlags flags, final SourceElement origin,
        final SourceEnvironment environment) {

        if (!flags.softDelete() || !adapterPlan.isReactive()) {

            return true;
        }

        if (!adapterPlan.hasR2dbcOutput()) {

            environment.error("softDelete = true cannot be applied to a reactive entity without an R2DBC store: "
                + "the soft delete is a flag column the R2DBC adapter writes, and a store-free reactive entity has "
                + "no row to flag — the declaration would be accepted and a delete would do whatever the "
                + "store-free output does. Remove softDelete, or persist the entity with @PersistR2dbc.", origin);
            return false;
        }
        return true;
    }
}
