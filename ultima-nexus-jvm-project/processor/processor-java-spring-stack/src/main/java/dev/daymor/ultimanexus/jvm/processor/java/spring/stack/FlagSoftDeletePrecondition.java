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

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Rejects the soft-delete declaration a blocking Spring Data JDBC or jOOQ entity cannot honour.
 *
 * <p>
 * Neither store has a soft delete of its own, so the framework keeps a {@code deleted} flag column that the generated
 * adapter hides, restores and lists rows through. That works for an entity whose rows are all visible to every caller
 * who may read the entity. A soft-deleting entity with row ownership is outside it: the owned ports take the caller's
 * scope as an argument and have no restore or trash peer, so the restore and the trash listing would be the one path
 * that does not narrow by owner — a caller could bring back, or list, another subject's deleted rows. The
 * declaration would otherwise be accepted and then quietly do the wrong thing, so it is rejected while the author is
 * still looking at the annotation.
 * </p>
 *
 * {@snippet :
 *
 * boolean ok = FlagSoftDeletePrecondition.check(metadata, type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveSoftDeletePrecondition
 * @since  0.9.0
 */
public final class FlagSoftDeletePrecondition {

    private FlagSoftDeletePrecondition() {

        // Not instantiable
    }

    /**
     * Verifies that a soft-deleting JDBC or jOOQ entity is one the adapter can soft-delete.
     *
     * <p>
     * The check is inert, and returns {@code true}, for an entity that is stored elsewhere or does not soft-delete.
     * </p>
     *
     * @param  metadata    the resolved entity metadata.
     * @param  origin      the declaration to anchor diagnostics on.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code true} when the declaration is supported; {@code false} when it was rejected.
     */
    public static
        boolean check(final EntityMetadata metadata, final SourceElement origin, final SourceEnvironment environment) {

        final boolean blockingFlagStore
            = metadata.adapterPlan().hasJdbcOutput() || metadata.adapterPlan().hasJooqOutput();

        if (!metadata.softDelete() || !blockingFlagStore || !metadata.owned()) {

            return true;
        }
        final String message = ownedMessage(metadata);
        environment.error(message, origin);
        return false;
    }

    private static String ownedMessage(final EntityMetadata metadata) {

        return "softDelete = true cannot be applied to a "
            + store(metadata)
            + " entity that is also @OwnedBy: the owned ports take the caller's scope as an argument and have no "
            + "restore or trash peer, so restoring or listing deleted rows would be the one path that does not "
            + "narrow by owner and could expose another subject's rows. Remove softDelete, or move the entity to "
            + "the JPA stack, where the owner filter also applies to the restore.";
    }

    private static String store(final EntityMetadata metadata) {

        if (metadata.adapterPlan().hasJdbcOutput()) {

            return "@PersistJdbc";
        }
        return "@PersistJooq";
    }
}
