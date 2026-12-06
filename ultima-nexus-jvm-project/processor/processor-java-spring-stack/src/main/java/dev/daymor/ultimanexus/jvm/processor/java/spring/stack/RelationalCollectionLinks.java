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
import java.util.Locale;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.DomainReferences;
import dev.daymor.ultimanexus.jvm.processor.common.DomainShape;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;

/**
 * The collection relationships a relational adapter writes itself: where the collection is stored, and how the domain
 * model hands its members over.
 *
 * <p>
 * Neither Spring Data JDBC nor Spring Data R2DBC writes a many-to-many join table, and neither writes a one-to-many
 * stored by the child's foreign key; the generated adapter does, from the ids of the collection a write carries. A
 * many-to-many is always written (a {@code null} collection means "not supplied" and leaves the links alone), a
 * one-to-many only when it is declared {@code patchable}, because its children are otherwise managed through their own
 * endpoints. The names follow the generated migration: the join table is {@code <owner>_<target>} with
 * {@code <owner>_id} and {@code <target>_id} columns (the owning side of a bidirectional pair names it), and a child
 * points at its parent through {@code <field>_id}.
 * </p>
 *
 * {@snippet :
 *
 * for (RelationalCollectionLinks.Link link: RelationalCollectionLinks.of(metadata)) {
 *
 *     String accessor = link.accessor(); // getTags
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcCollectionLinks
 * @see    R2dbcCollectionLinks
 * @since  0.9.0
 */
final class RelationalCollectionLinks {

    /** The suffix of a key column. */
    private static final String ID_SUFFIX = "_id";

    /** The identifier column of every generated table. */
    private static final String ID_COLUMN = "id";

    private RelationalCollectionLinks() {

        // Not instantiable
    }

    /**
     * Returns the collections the entity's adapter writes, in declaration order.
     *
     * @param  metadata the entity metadata.
     * @return          the links, possibly empty.
     */
    static List<Link> of(final EntityMetadata metadata) {

        return of(metadata, false);
    }

    /**
     * Returns the collections the entity's adapter writes, in declaration order.
     *
     * @param  metadata      the entity metadata.
     * @param  modelIsEntity whether the adapter's port speaks the stored entity itself, a bean, whatever domain model
     *                       the application declared.
     * @return               the links, possibly empty.
     */
    static List<Link> of(final EntityMetadata metadata, final boolean modelIsEntity) {

        final List<Link> links = new ArrayList<>();

        for (final PropertyDescriptor property: metadata.properties()) {

            if (!property.isRelationship()) {

                continue;
            }
            final RelationshipDescriptor relationship = property.relationship();

            if (relationship.type() == RelationshipDescriptor.Type.MANY_TO_MANY) {

                links.add(joinTable(metadata, property, modelIsEntity));
            } else if (relationship.type() == RelationshipDescriptor.Type.ONE_TO_MANY && relationship.patchable()) {

                links.add(children(metadata, property, modelIsEntity));
            }
        }
        return List.copyOf(links);
    }

    private static
        Link joinTable(final EntityMetadata metadata, final PropertyDescriptor property, final boolean modelIsEntity) {

        final RelationshipDescriptor relationship = property.relationship();
        final String owner = NamingConventions.toSnakeCase(metadata.entitySimpleName());
        final String target = NamingConventions.toSnakeCase(relationship.targetSourceType().simpleName());
        final String table;

        if (relationship.mappedBy().isEmpty()) {

            table = owner + '_' + target;
        } else {

            table = target + '_' + owner;
        }
        return new Link(property, Kind.JOIN_TABLE, table, owner + ID_SUFFIX, target + ID_SUFFIX,
            relationship.targetAccess().tenantScoped(), accessor(metadata, property, modelIsEntity),
            elementType(metadata, property, modelIsEntity), idAccessor(metadata, property, modelIsEntity));
    }

    private static
        Link children(final EntityMetadata metadata, final PropertyDescriptor property, final boolean modelIsEntity) {

        final RelationshipDescriptor relationship = property.relationship();
        final String childField;

        if (relationship.mappedBy().isEmpty()) {

            childField = relationship.inverseFieldName();
        } else {

            childField = relationship.mappedBy();
        }
        final String foreignKey;

        if (relationship.joinColumn().isEmpty()) {

            foreignKey = NamingConventions.toSnakeCase(childField) + ID_SUFFIX;
        } else {

            foreignKey = relationship.joinColumn();
        }
        return new Link(property, Kind.CHILDREN,
            NamingConventions.toSnakeCase(relationship.targetSourceType().simpleName()).toLowerCase(Locale.ROOT),
            foreignKey, ID_COLUMN, relationship.targetAccess().tenantScoped(),
            accessor(metadata, property, modelIsEntity), elementType(metadata, property, modelIsEntity),
            idAccessor(metadata, property, modelIsEntity));
    }

    // The domain model may be a record or a bean, whichever the application declared.
    private static
        String accessor(final EntityMetadata metadata, final PropertyDescriptor property, final boolean modelIsEntity) {

        return GetterNames.toAccessorName(property.fieldName(), property.type(), shape(metadata, modelIsEntity));
    }

    /**
     * Returns the type of a member of the collection on the model the adapter's port speaks: the related entity when
     * the entity is the model, otherwise the related type the domain model holds, which is the related generated
     * model when the related type has one.
     *
     * @param  metadata      the entity metadata.
     * @param  property      the collection property.
     * @param  modelIsEntity whether the adapter's port speaks the stored entity itself.
     * @return               the member type.
     */
    static ClassName elementType(
        final EntityMetadata metadata, final PropertyDescriptor property, final boolean modelIsEntity) {

        if (!modelIsEntity && generatesDomainModel(metadata)) {

            return DomainReferences.heldTargetType(property);
        }
        return property.relationship().targetEntityType();
    }

    /**
     * Returns the accessor reading a member's id: a bean getter for a generated entity or model, the record
     * component of a related source type that generates no model of its own.
     *
     * @param  metadata      the entity metadata.
     * @param  property      the collection property.
     * @param  modelIsEntity whether the adapter's port speaks the stored entity itself.
     * @return               the id accessor name.
     */
    static String idAccessor(
        final EntityMetadata metadata, final PropertyDescriptor property, final boolean modelIsEntity) {

        final GetterNames.OwnerShape shape;

        if (!modelIsEntity && generatesDomainModel(metadata) && !DomainReferences.heldAsRelatedModel(property)) {

            shape = GetterNames.OwnerShape.RECORD;
        } else {

            shape = GetterNames.OwnerShape.BEAN;
        }
        return GetterNames.toAccessorName(ID_COLUMN, metadata.boxedIdType(), shape);
    }

    // The model is a record or a bean when the application generates a distinct one; the stored entity is a bean.
    private static GetterNames.OwnerShape shape(final EntityMetadata metadata, final boolean modelIsEntity) {

        if (!modelIsEntity && generatesDomainModel(metadata)) {

            return DomainShape.of(metadata);
        }
        return GetterNames.OwnerShape.BEAN;
    }

    private static boolean generatesDomainModel(final EntityMetadata metadata) {

        return !metadata.naming()
            .dtoTypology()
            .domainTypeOr(metadata.entityTypeName())
            .equals(metadata.entityTypeName());
    }

    /** How a collection is stored. */
    enum Kind {

        /** A many-to-many join table. */
        JOIN_TABLE,

        /** A one-to-many stored by the child's foreign key. */
        CHILDREN
    }

    /**
     * One collection an adapter writes.
     *
     * @param property     the collection property.
     * @param kind         how it is stored.
     * @param table        the join table, or the child table.
     * @param ownerColumn  the column referencing the owning row: in the join table, or the child's foreign key.
     * @param targetColumn the join table's column referencing the related row; the child table's identifier column.
     * @param tenantScoped whether the related rows belong to a tenant, so a member must be one of the caller's.
     * @param accessor     the accessor reading the collection off the domain model.
     * @param elementType  the type of a member of the collection on the domain model.
     * @param idAccessor   the accessor reading a member's id.
     */
    @SuppressWarnings("checkstyle:RecordComponentNumber")
    record Link(
        PropertyDescriptor property, Kind kind, String table, String ownerColumn, String targetColumn,
        boolean tenantScoped, String accessor, ClassName elementType, String idAccessor) {

        /**
         * Returns the name of the constant holding the description of this collection's storage.
         *
         * @return the constant name.
         */
        String constantName() {

            return NamingConventions.toSnakeCase(property.fieldName()).toUpperCase(Locale.ROOT) + "_LINKS";
        }

        /**
         * Returns the simple name of the related entity, which names a refused member.
         *
         * @return the related entity's name.
         */
        String targetName() {

            return property.relationship().targetSourceType().simpleName();
        }

        /**
         * Returns the related entity's stored type.
         *
         * @return the entity type.
         */
        ClassName targetEntity() {

            return property.relationship().targetEntityType();
        }
    }
}
