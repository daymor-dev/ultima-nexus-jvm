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

import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Rejects the reactive bulk operations whose single-row write is not exposed.
 *
 * <p>
 * A reactive entity serves every bulk operation, each over the single-row write of the same kind: the
 * body-driven ones ({@code UPDATE_ALL}, {@code PATCH_ALL}, {@code DELETE_ALL_BY_ID}) over {@code UPDATE_BY_ID},
 * {@code PATCH_BY_ID} and {@code DELETE_BY_ID}, the predicate-driven ones ({@code UPDATE_FILTERED},
 * {@code PATCH_FILTERED}, {@code DELETE_FILTERED}, {@code DELETE_ALL}) over the same writes plus the filtered
 * find that selects the rows (see {@code ReactiveFilteredWrites} for why they run row by row). Without this
 * check an operation listed without its write would be accepted and silently not generated, and the first sign
 * would be a client getting {@code 405} from a route the annotation promised.
 * </p>
 *
 * {@snippet :
 *
 * boolean ok = ReactiveBulkPrecondition.check(adapterPlan, operations, bulkConfig, type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveBulkSaveAll
 * @see    ReactiveBulkOperations
 * @see    ReactiveFilteredBulk
 * @since  0.9.0
 */
// Every diagnostic goes through the environment; PMD reads the error(..) call as an unguarded logger call.
@SuppressWarnings("PMD.GuardLogStatement")
final class ReactiveBulkPrecondition {

    /** The opening of every diagnostic. */
    private static final String LISTS = "@Bulk lists ";

    private ReactiveBulkPrecondition() {

        // Not instantiable
    }

    /**
     * Verifies that a reactive entity lists only bulk operations the reactive stack serves, and that each has
     * its single-row write.
     *
     * @param  adapterPlan the entity's resolved adapter plan.
     * @param  operations  the entity's resolved CRUD operations.
     * @param  bulk        the resolved {@code @Bulk} block.
     * @param  origin      the declaration to anchor the diagnostic on.
     * @param  environment the environment the diagnostic is reported through.
     * @return             {@code true} when the entity is not reactive or lists only servable operations.
     */
    static boolean check(
        final AdapterPlan adapterPlan, final CrudOperationSet operations, final BulkConfig bulk,
        final SourceElement origin, final SourceEnvironment environment) {

        if (!adapterPlan.isReactive()) {

            return true;
        }
        final Set<BulkOperation> unbacked = unbacked(operations, bulk);

        if (unbacked.isEmpty()) {

            return true;
        }
        final String names = unbacked.stream().map(BulkOperation::name).collect(Collectors.joining(", "));
        environment.error(LISTS
            + names
            + " on a reactive entity that does not expose what it runs over: UPDATE_ALL needs UPDATE_BY_ID, "
            + "PATCH_ALL needs PATCH_BY_ID, DELETE_ALL_BY_ID needs DELETE_BY_ID, UPDATE_FILTERED needs "
            + "UPDATE_BY_ID and FIND_ALL, PATCH_FILTERED needs PATCH_BY_ID and FIND_ALL, and DELETE_FILTERED and "
            + "DELETE_ALL need DELETE_BY_ID and FIND_ALL among the CRUD operations the entity exposes.", origin);
        return false;
    }

    private static Set<BulkOperation> unbacked(final CrudOperationSet operations, final BulkConfig bulk) {

        final Set<BulkOperation> missing = EnumSet.noneOf(BulkOperation.class);

        for (final BulkOperation operation: bulk.operations()) {

            if (!backed(operation, operations)) {

                missing.add(operation);
            }
        }
        return missing;
    }

    private static boolean backed(final BulkOperation operation, final CrudOperationSet operations) {

        return switch (operation) {

            case UPDATE_ALL -> operations.hasUpdateById();
            case PATCH_ALL -> operations.hasPatchById();
            case DELETE_ALL_BY_ID -> operations.hasDeleteById();
            case UPDATE_FILTERED -> operations.hasUpdateById() && operations.hasFindAll();
            case PATCH_FILTERED -> operations.hasPatchById() && operations.hasFindAll();
            case DELETE_FILTERED, DELETE_ALL -> operations.hasDeleteById() && operations.hasFindAll();
            default -> true;
        };
    }
}
