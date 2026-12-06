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

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationKind;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientParameter;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientPathBase;

/**
 * Plans the client operations reading the preview of an owned entity whose read grant declares one.
 *
 * <p>
 * Two operations, {@code findAllPreviews} and {@code findPreviewById}, answer the generated
 * {@code {Entity}Preview} record. They are planned like every other operation, so the typed Java client and the
 * multiplatform client carry them from one description.
 * </p>
 *
 * {@snippet :
 *
 * ClientPreviewPlanner.plan(operations, metadata);
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnershipPreviewGenerator
 * @since  0.9.0
 */
final class ClientPreviewPlanner {

    /** The identifier path parameter. */
    private static final String ID = "id";

    private ClientPreviewPlanner() {

        // Not instantiable
    }

    /**
     * Adds the preview operations when the entity serves a preview.
     *
     * @param operations the operation list being assembled.
     * @param metadata   the entity metadata.
     */
    static void plan(final List<ClientOperationDescriptor> operations, final EntityMetadata metadata) {

        if (!OwnershipPreviewGenerator.served(metadata)) {

            return;
        }
        operations
            .add(new ClientOperationDescriptor("findAllPreviews", "GET", "/previews", List.of(), List.of(), null, null,
                OwnershipPreviewGenerator.previewType(metadata), ClientOperationKind.EXCHANGE, ClientPathBase.ENTITY));
        operations.add(new ClientOperationDescriptor("findPreviewById", "GET", "/{id}/preview",
            List.of(new ClientParameter(ID, metadata.boxedIdType(), ID)), List.of(), null,
            OwnershipPreviewGenerator.previewType(metadata), null, ClientOperationKind.EXCHANGE,
            ClientPathBase.ENTITY));
    }
}
