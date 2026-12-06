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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationKind;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientParameter;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientPathBase;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;

/**
 * Plans the typed-client methods for an entity's collection-valued relationship
 * sub-resources, mirroring the many-to-many link controller exactly.
 *
 * <p>
 * For each collection relationship the entity exposes and whose codegen flags
 * enable it, the planner emits the matching sub-resource call under
 * {@code /{id}/<relation>}: {@code find<Relation>} decodes a page of the target
 * model, {@code count<Relation>} returns the linked count, {@code has<Relation>}
 * probes existence of any link, and {@code link<Relation>} /
 * {@code unlink<Relation>} / {@code isLinked<Relation>} act on a single
 * {@code /{targetId}} pair. The target identifier shares the owner's id type, as
 * the framework's link surface requires.
 * </p>
 *
 * {@snippet :
 *
 * List<ClientOperationDescriptor> ops = new ArrayList<>();
 * ClientRelationshipPlanner.plan(ops, metadata);
 * }
 *
 * @author Malcolm Rozé
 * @see    ClientOperationPlanner
 * @since  0.9.0
 */
final class ClientRelationshipPlanner {

    /** The owner-id path-parameter name. */
    private static final String ID = "id";

    /** The target-id path-parameter and wire name. */
    private static final String TARGET_ID = "targetId";

    /** HTTP GET. */
    private static final String GET = "GET";

    /** HTTP PUT. */
    private static final String PUT = "PUT";

    /** HTTP DELETE. */
    private static final String DELETE = "DELETE";

    /** HTTP HEAD. */
    private static final String HEAD = "HEAD";

    /** The owner-id path prefix every relationship endpoint sits under. */
    private static final String OWNER_PREFIX = "/{id}";

    /** The single-link path suffix. */
    private static final String LINK_SUFFIX = "/{targetId}";

    /** The count sub-resource suffix. */
    private static final String COUNT_SUFFIX = "/count";

    /** The page-number query parameter of a collection read. */
    private static final String PAGE = "page";

    /** The page-size query parameter of a collection read. */
    private static final String SIZE = "size";

    private ClientRelationshipPlanner() {

        // Not instantiable
    }

    /**
     * The to-many relationships a client links and unlinks, by field name.
     *
     * <p>
     * An offline repository queues those two operations, so it asks for exactly the set {@link #plan} turns into
     * {@code link} and {@code unlink} methods.
     * </p>
     *
     * @param  metadata the entity.
     * @return          the field names, in declaration order.
     */
    static List<String> linkableFields(final EntityMetadata metadata) {

        final List<String> fields = new ArrayList<>();

        for (final PropertyDescriptor property: metadata.properties()) {

            if (property.isRelationship() && property.relationship().isCollection() && property.relationship().link()) {

                fields.add(property.fieldName());
            }
        }
        return List.copyOf(fields);
    }

    /**
     * The to-many relationships a client both links and reads, by field name.
     *
     * <p>
     * An offline repository reads the links of every row on a pull through the client's {@code find} of the
     * relationship, so it asks for exactly the relationships that have one.
     * </p>
     *
     * @param  metadata the entity.
     * @return          the field names, in declaration order.
     */
    static List<String> readableLinkFields(final EntityMetadata metadata) {

        final List<String> fields = new ArrayList<>();

        for (final PropertyDescriptor property: metadata.properties()) {

            if (property.isRelationship()
                && property.relationship().isCollection()
                && property.relationship().link()
                && property.relationship().find()) {

                fields.add(property.fieldName());
            }
        }
        return List.copyOf(fields);
    }

    /**
     * Appends the relationship sub-resource client operations to
     * {@code operations}.
     *
     * @param operations the accumulating operation list.
     * @param metadata   the entity metadata.
     */
    static void plan(final List<ClientOperationDescriptor> operations, final EntityMetadata metadata) {

        final TypeName idType = metadata.boxedIdType();

        for (final PropertyDescriptor property: metadata.properties()) {

            if (property.isRelationship()) {

                final RelationshipDescriptor relationship = property.relationship();

                if (relationship.isCollection()) {

                    appendRelationship(operations, idType, property.fieldName(), relationship);
                }
            }
        }
    }

    private static void appendRelationship(
        final List<ClientOperationDescriptor> operations, final TypeName idType, final String fieldName,
        final RelationshipDescriptor relationship) {

        final String relationName = NamingConventions.capitalize(fieldName);
        final String base = OWNER_PREFIX + relationship.targetRestPath();

        if (relationship.find()) {

            operations.add(findOperation(relationName, base, idType, relationship.targetModelType()));
        }

        if (relationship.count()) {

            operations
                .add(ownerOnlyOperation("count" + relationName, GET, base + COUNT_SUFFIX, idType, TypeName.LONG.box()));
        }

        if (relationship.exists()) {

            operations.add(ownerOnlyOperation("has" + relationName, HEAD, base, idType, TypeName.BOOLEAN));
        }

        if (relationship.link()) {

            appendLinkOperations(operations, relationName, base + LINK_SUFFIX, idType);
        }
    }

    private static void appendLinkOperations(
        final List<ClientOperationDescriptor> operations, final String relationName, final String linkPath,
        final TypeName idType) {

        operations.add(linkPairOperation("link" + relationName, PUT, linkPath, idType, null));
        operations.add(linkPairOperation("unlink" + relationName, DELETE, linkPath, idType, null));
        operations.add(linkPairOperation("isLinked" + relationName, HEAD, linkPath, idType, TypeName.BOOLEAN));
    }

    // Paged like findAll, because the server answers a page whatever the client asks: a read without
    // page and size got the server's default page and nothing past it, with no way to ask for more.
    private static ClientOperationDescriptor findOperation(
        final String relationName, final String base, final TypeName idType, final ClassName targetModel) {

        return new ClientOperationDescriptor("find" + relationName, GET, base,
            List.of(new ClientParameter(ID, idType, ID)),
            List.of(new ClientParameter(PAGE, ClassName.get(Integer.class), PAGE),
                new ClientParameter(SIZE, ClassName.get(Integer.class), SIZE)),
            null, ClientClassNames.CLIENT_PAGE, targetModel, ClientOperationKind.EXCHANGE, ClientPathBase.ENTITY);
    }

    private static ClientOperationDescriptor ownerOnlyOperation(
        final String name, final String method, final String path, final TypeName idType, final TypeName responseType) {

        return new ClientOperationDescriptor(name, method, path, List.of(new ClientParameter(ID, idType, ID)),
            List.of(), null, responseType, null, ClientOperationKind.EXCHANGE, ClientPathBase.ENTITY);
    }

    private static ClientOperationDescriptor linkPairOperation(
        final String name, final String method, final String path, final TypeName idType,
        final @Nullable TypeName responseType) {

        return new ClientOperationDescriptor(name, method, path,
            List.of(new ClientParameter(ID, idType, ID), new ClientParameter(TARGET_ID, idType, TARGET_ID)), List.of(),
            null, responseType, null, ClientOperationKind.EXCHANGE, ClientPathBase.ENTITY);
    }
}
