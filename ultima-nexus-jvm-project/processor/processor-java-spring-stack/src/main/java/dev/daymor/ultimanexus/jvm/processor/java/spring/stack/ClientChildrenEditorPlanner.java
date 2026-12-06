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

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.ParameterizedTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.ChildrenEditing;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationKind;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientParameter;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientPathBase;

/**
 * Plans the typed-client methods of a parent's ordered-children editors.
 *
 * <p>
 * Kept apart from the shared operation plan: the multiplatform client renders the same endpoints with its own runtime
 * types ({@link KmpChildrenEditors}), while the Java client names the typed records of the client contract, so only
 * the Java client appends these.
 * </p>
 *
 * {@snippet :
 *
 * List<ClientOperationDescriptor> operations = ClientChildrenEditorPlanner.plan(metadata);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ClientChildrenEditorPlanner {

    /** The id path-parameter name. */
    private static final String ID = "id";

    private ClientChildrenEditorPlanner() {

        // Not instantiable
    }

    /**
     * Plans a read and a replace per collection declaring the editor.
     *
     * @param  metadata the parent entity.
     * @return          the operations, in declaration order; empty when it declares none.
     */
    static List<ClientOperationDescriptor> plan(final EntityMetadata metadata) {

        final List<ClientOperationDescriptor> operations = new ArrayList<>();
        final ClientParameter id = new ClientParameter(ID, metadata.boxedIdType(), ID);

        for (final KmpChildrenEditors editor: KmpChildrenEditors.of(metadata)) {

            final String path = ChildrenEditing.restPath(editor.collection());

            operations.add(new ClientOperationDescriptor(editor.readMethod(), "GET", path, List.of(id), List.of(), null,
                ClientClassNames.CLIENT_CHILD_EDITOR, null, ClientOperationKind.EXCHANGE, ClientPathBase.ENTITY));
            operations.add(new ClientOperationDescriptor(editor.replaceMethod(), "PUT", path, List.of(id), List.of(),
                ParameterizedTypeName.get(ClientClassNames.LIST, ClientClassNames.CLIENT_CHILD_ROW),
                ClientClassNames.CLIENT_CHILD_EDITOR, null, ClientOperationKind.EXCHANGE, ClientPathBase.ENTITY));
        }
        return operations;
    }
}
