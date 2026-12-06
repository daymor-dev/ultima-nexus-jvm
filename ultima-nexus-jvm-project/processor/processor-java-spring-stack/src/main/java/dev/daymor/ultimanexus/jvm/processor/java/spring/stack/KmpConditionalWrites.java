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

import java.util.List;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationDescriptor;

/**
 * Decides which operations of a generated multiplatform client can be made
 * conditional, and renders the pieces that do it.
 *
 * <p>
 * A versioned entity's by-id writes take an optional {@code ifMatch}: the
 * server refuses a write whose version is no longer the row's, so an offline
 * edit that lost to another device is not applied over it. The parameter is
 * optional, so a caller that tracks no version is unchanged.
 * </p>
 *
 * {@snippet :
 *
 * if (KmpConditionalWrites.applies(metadata, operation)) {
 *
 *     parameters.add(KmpConditionalWrites.PARAMETER);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class KmpConditionalWrites {

    /** The optional precondition parameter declaration. */
    static final String PARAMETER = "ifMatch: String? = null";

    /** The by-id writes that accept a precondition. */
    private static final Set<String> OPERATIONS
        = Set.of("updateById", "patchById", "deleteById", ClientHistoryPlanner.RESTORE_REVISION);

    private KmpConditionalWrites() {

        // Not instantiable
    }

    /**
     * Returns whether the client of the entity has any conditional write.
     *
     * @param  metadata the entity.
     * @return          whether it is versioned.
     */
    static boolean enabled(final EntityMetadata metadata) {

        return metadata.versioned();
    }

    /**
     * Returns whether the operation takes a precondition.
     *
     * @param  metadata  the entity.
     * @param  operation the operation.
     * @return           whether it is a by-id write of a versioned entity.
     */
    static boolean applies(final EntityMetadata metadata, final ClientOperationDescriptor operation) {

        return enabled(metadata) && OPERATIONS.contains(operation.methodName());
    }

    /**
     * Adds the precondition parameter when the operation takes one.
     *
     * @param parameters the parameter declarations being built.
     * @param metadata   the entity.
     * @param operation  the operation.
     */
    static void addParameter(
        final List<String> parameters, final EntityMetadata metadata, final ClientOperationDescriptor operation) {

        if (applies(metadata, operation)) {

            parameters.add(PARAMETER);
        }
    }
}
