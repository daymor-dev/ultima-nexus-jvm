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

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Rejects a bulk save on an entity whose save is internal.
 *
 * <p>
 * {@code CrudOperation.SAVE_INTERNAL} keeps the save out of every transport. A bulk
 * {@code SAVE_ALL} is a transport create of its own (a collection {@code POST}, a bulk message), so it
 * would reintroduce the create the entity chose not to expose.
 * </p>
 *
 * {@snippet :
 *
 * boolean ok = InternalSavePrecondition.check(metadata.operations(), bulkConfig, source, environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class InternalSavePrecondition {

    private InternalSavePrecondition() {

        // Not instantiable
    }

    /**
     * Verifies that an internal save is not combined with a bulk save.
     *
     * @param  operations  the entity's resolved operations.
     * @param  bulk        the entity's bulk configuration.
     * @param  origin      the declaration to anchor diagnostics on.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code true} when no transport create is declared next to the internal save.
     */
    static boolean check(
        final CrudOperationSet operations, final BulkConfig bulk, final SourceElement origin,
        final SourceEnvironment environment) {

        if (!operations.hasSave() || operations.exposesSave() || !bulk.operations().contains(BulkOperation.SAVE_ALL)) {

            return true;
        }
        environment.error("The save is internal (CrudOperation.SAVE_INTERNAL), but @Bulk lists SAVE_ALL, which "
            + "creates rows over a transport. List the @Bulk operations without SAVE_ALL, or declare "
            + "CrudOperation.SAVE instead of SAVE_INTERNAL.", origin);
        return false;
    }
}
