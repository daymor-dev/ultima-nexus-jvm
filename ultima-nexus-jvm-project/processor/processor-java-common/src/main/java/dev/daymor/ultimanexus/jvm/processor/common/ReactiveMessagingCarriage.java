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

package dev.daymor.ultimanexus.jvm.processor.common;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;

/**
 * Which restore, patch and body-driven bulk commands an entity's reactive messaging input carries.
 *
 * <p>
 * One definition shared by the generator that emits the reactive restore, patch and bulk functions and by the generated
 * functional-test suites that drive them, so a suite can never be emitted for a function the generator did not
 * produce, nor a function go unproven. A command is carried when the entity exposes the single-row operation the
 * reactive service builds it on, persists through R2DBC, and - for the bulk commands - has not opted out through
 * {@link BulkDeliverySemantic#NONE}. The restore is carried by a soft-deleting, restorable entity that can be deleted,
 * because that is the only way a row reaches the trash.
 * </p>
 *
 * {@snippet :
 *
 * if (ReactiveMessagingCarriage.carriesPatch(metadata)) {
 *
 *     // emit the patch function
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    AdapterPlan#hasReactiveMessagingInput()
 * @since  0.9.0
 */
public final class ReactiveMessagingCarriage {

    private ReactiveMessagingCarriage() {

        // Not instantiable
    }

    /**
     * Returns whether the reactive messaging input carries the merge-patch command.
     *
     * @param  metadata the entity metadata.
     * @return          {@code true} when the entity exposes a patch over R2DBC and its messaging input carries it.
     */
    public static boolean carriesPatch(final EntityMetadata metadata) {

        final AdapterPlan plan = metadata.adapterPlan();
        return plan.hasReactiveMessagingInput()
            && plan.hasR2dbcOutput()
            && metadata.operations().hasPatchById()
            && plan.carriesMessagingOperation(CrudOperation.PATCH_BY_ID);
    }

    /**
     * Returns whether the reactive messaging input carries the soft-delete restore command.
     *
     * @param  metadata the entity metadata.
     * @return          {@code true} when the entity is restorable, can be deleted and persists through R2DBC.
     */
    public static boolean carriesRestore(final EntityMetadata metadata) {

        final AdapterPlan plan = metadata.adapterPlan();
        return plan.hasReactiveMessagingInput()
            && plan.hasR2dbcOutput()
            && metadata.restorable()
            && metadata.operations().hasDeleteById();
    }

    /**
     * Returns whether the reactive messaging input carries the bulk save-all command.
     *
     * @param  metadata the entity metadata.
     * @param  bulk     the resolved {@code @Bulk} block.
     * @return          {@code true} when {@code SAVE_ALL} is enabled over a create the entity exposes.
     */
    public static boolean carriesSaveAll(final EntityMetadata metadata, final BulkConfig bulk) {

        return carriesBulk(metadata)
            && bulk.operations().contains(BulkOperation.SAVE_ALL)
            && metadata.operations().exposesSave();
    }

    /**
     * Returns whether the reactive messaging input carries the bulk update-all command.
     *
     * @param  metadata the entity metadata.
     * @param  bulk     the resolved {@code @Bulk} block.
     * @return          {@code true} when {@code UPDATE_ALL} is enabled over an update the entity exposes.
     */
    public static boolean carriesUpdateAll(final EntityMetadata metadata, final BulkConfig bulk) {

        return carriesBulk(metadata)
            && bulk.operations().contains(BulkOperation.UPDATE_ALL)
            && metadata.operations().hasUpdateById();
    }

    /**
     * Returns whether the reactive messaging input carries the bulk delete-all command.
     *
     * @param  metadata the entity metadata.
     * @param  bulk     the resolved {@code @Bulk} block.
     * @return          {@code true} when {@code DELETE_ALL_BY_ID} is enabled over a delete the entity exposes.
     */
    public static boolean carriesDeleteAll(final EntityMetadata metadata, final BulkConfig bulk) {

        return carriesBulk(metadata)
            && bulk.operations().contains(BulkOperation.DELETE_ALL_BY_ID)
            && metadata.operations().hasDeleteById();
    }

    private static boolean carriesBulk(final EntityMetadata metadata) {

        final AdapterPlan plan = metadata.adapterPlan();
        return plan.hasReactiveMessagingInput()
            && plan.hasR2dbcOutput()
            && plan.bulkDelivery() != BulkDeliverySemantic.NONE;
    }
}
