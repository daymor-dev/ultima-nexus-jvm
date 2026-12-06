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

import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationKind;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientParameter;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientPathBase;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;

/**
 * Plans the typed-client operation that creates an entity under its parent.
 *
 * <p>
 * A {@code @ManyToOne} declaring {@code SUB_RESOURCE} generates
 * {@code POST /parents/{parentId}/children}, which takes the child's request
 * body and the parent from the path. Only the child knows both its request and
 * its response shapes, so the operation belongs to the child's client, named
 * after the relationship: a {@code Book} with a {@code shelf} gets
 * {@code saveUnderShelf(shelfId, body)}. The path is the parent's, so it is
 * planned from the service root rather than under the child's own path.
 * </p>
 *
 * {@snippet :
 *
 * ClientSubResourcePlanner.plan(operations, metadata);
 * }
 *
 * @author Malcolm Rozé
 * @see    SubResourceCoordinator
 * @since  0.9.0
 */
final class ClientSubResourcePlanner {

    /** The prefix every create-under-parent method carries. */
    private static final String SAVE_UNDER = "saveUnder";

    /** The suffix the parent's path variable carries, as the server names it. */
    private static final String ID_SUFFIX = "Id";

    private ClientSubResourcePlanner() {

        // Not instantiable
    }

    /**
     * Appends one create-under-parent operation per sub-resource relationship.
     *
     * @param operations the accumulating operation list.
     * @param metadata   the entity metadata.
     */
    static void plan(final List<ClientOperationDescriptor> operations, final EntityMetadata metadata) {

        for (final PropertyDescriptor property: metadata.properties()) {

            if (property.isRelationship() && servesCreate(property.relationship())) {

                operations.add(saveUnder(metadata, property.relationship()));
            }
        }
    }

    private static boolean servesCreate(final RelationshipDescriptor relationship) {

        return relationship.type() == RelationshipDescriptor.Type.MANY_TO_ONE && relationship.subResource();
    }

    private static
        ClientOperationDescriptor saveUnder(final EntityMetadata metadata, final RelationshipDescriptor relationship) {

        final String field = relationship.inverseFieldName();
        final String parentId = field + ID_SUFFIX;
        final TypeName idType = metadata.boxedIdType();
        final String path = relationship.targetRestPath() + "/{" + parentId + '}' + metadata.restPath();

        return new ClientOperationDescriptor(SAVE_UNDER + NamingConventions.capitalize(field), "POST", path,
            List.of(new ClientParameter(parentId, idType, parentId)), List.of(), DomainTypes.requestOf(metadata),
            DomainTypes.responseOf(metadata), null, ClientOperationKind.EXCHANGE, ClientPathBase.SERVICE);
    }
}
