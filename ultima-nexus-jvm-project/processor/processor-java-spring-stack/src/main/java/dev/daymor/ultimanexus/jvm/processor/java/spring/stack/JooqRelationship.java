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
import java.util.Locale;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ForeignKeyColumns;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;

/**
 * How one relationship of a jOOQ-persisted entity maps onto the schema.
 *
 * <p>
 * jOOQ has no association mapping of its own: there is no lazy proxy and
 * no cascade, so every relationship resolves to columns the adapter reads
 * and writes explicitly. This record is that resolution, computed once per
 * property so the read path, the write path and the precondition all agree
 * on the same table and column names.
 * </p>
 *
 * <p>
 * A to-one relationship owns a foreign-key column on the entity's own
 * table and is written with the related row's id. A many-to-many
 * relationship owns no column at all: its rows live in a join table the
 * adapter rewrites after saving. An inverse side — a {@code mappedBy}
 * collection or a one-to-many — owns nothing and is skipped, because the
 * other side's foreign key already carries the association.
 * </p>
 *
 * {@snippet :
 *
 * List<JooqRelationship> owned = JooqRelationship.ownedBy(metadata);
 *
 * for (JooqRelationship relationship: owned) {
 *
 *     if (relationship.isToOne()) {
 *
 *         // .set(TRACK.ALBUM_ID, entity.getAlbum().getId())
 *     }
 * }
 * }
 *
 * @param  property     the property this relationship was resolved from.
 * @param  columnName   the owned foreign-key column, empty for a join
 *                      table.
 * @param  joinTable    the owned join table, empty for a foreign key.
 * @param  ownerColumn  the join table's column referencing the owning
 *                      entity, empty for a foreign key.
 * @param  targetColumn the join table's column referencing the related
 *                      entity, empty for a foreign key.
 * @author              Malcolm Rozé
 * @see                 JooqOutputAdapterGenerator
 * @since               0.9.0
 */
public record JooqRelationship(
    PropertyDescriptor property, String columnName, String joinTable, String ownerColumn, String targetColumn) {

    /** The suffix every foreign-key and join-table key column carries. */
    private static final String ID_SUFFIX = "_id";

    /**
     * Resolves every relationship the entity itself owns storage for, in
     * declaration order.
     *
     * <p>
     * Inverse sides are excluded: they are read through the owning side's
     * key and writing them would write the same association twice.
     * </p>
     *
     * @param  metadata the entity whose relationships are resolved.
     * @return          the owned relationships, possibly empty.
     */
    public static List<JooqRelationship> ownedBy(final EntityMetadata metadata) {

        return metadata.properties().stream().filter(JooqRelationship::owns).map(p -> of(metadata, p)).toList();
    }

    /**
     * Returns whether the property owns storage on the entity's own side.
     *
     * @param  property the property to test.
     * @return          whether the entity stores this relationship.
     */
    private static boolean owns(final PropertyDescriptor property) {

        if (!property.isRelationship()) {

            return false;
        }
        final RelationshipDescriptor relationship = property.relationship();

        if (relationship.isToOne()) {

            return relationship.mappedBy().isEmpty();
        }
        return relationship.type() == RelationshipDescriptor.Type.MANY_TO_MANY && relationship.mappedBy().isEmpty();
    }

    private static JooqRelationship of(final EntityMetadata metadata, final PropertyDescriptor property) {

        final RelationshipDescriptor relationship = property.relationship();

        if (relationship.isToOne()) {

            return new JooqRelationship(property, ForeignKeyColumns.of(property), "", "", "");
        }
        final String ownerTable = NamingConventions.toSnakeCase(metadata.entitySimpleName());
        final String targetTable = NamingConventions.toSnakeCase(relationship.targetSourceType().simpleName());
        return new JooqRelationship(property, "", ownerTable + '_' + targetTable, ownerTable + ID_SUFFIX,
            targetTable + ID_SUFFIX);
    }

    /**
     * Returns whether this relationship is stored as a foreign-key column
     * on the entity's own table.
     *
     * @return whether the relationship is to-one.
     */
    public boolean isToOne() {

        return property.relationship().isToOne();
    }

    /**
     * Returns the getter reading this relationship off the entity.
     *
     * @return the accessor name.
     */
    public String getterName() {

        return GetterNames.toGetterName(property.fieldName(), property.type());
    }

    /**
     * Returns the related entity's type, used to read its id when writing
     * the foreign key.
     *
     * @return the related entity type.
     */
    public ClassName targetEntityType() {

        return property.relationship().targetEntityType();
    }

    /**
     * Returns the related type as the domain model declares it, which is
     * what a collection read off the model holds.
     *
     * @return the related source type.
     */
    public ClassName targetSourceType() {

        return property.relationship().targetSourceType();
    }

    /**
     * Returns the type the model holds for this relationship — a
     * collection's element type, or a to-one's own type.
     *
     * <p>
     * Taken from the property's own declared type rather than assumed:
     * an application that generates a distinct domain model holds the
     * model there, while one whose entity is its model holds the entity.
     * </p>
     *
     * @return the collection's element type.
     */
    public TypeName elementType() {

        if (property.type() instanceof final ParameterizedTypeName parameterized
            && !parameterized.typeArguments.isEmpty()) {

            return parameterized.typeArguments.get(0);
        }
        return property.type();
    }

    /**
     * Returns the jOOQ {@code Tables} member of the table this
     * relationship's rows live in — the join table for a many-to-many.
     *
     * @return the uppercase table member name.
     */
    public String joinTableMember() {

        return joinTable.toUpperCase(Locale.ROOT);
    }

    /**
     * Returns the jOOQ column member of the foreign key this
     * relationship owns.
     *
     * @return the uppercase column member name.
     */
    public String columnMember() {

        return columnName.toUpperCase(Locale.ROOT);
    }

    /**
     * Returns the jOOQ column member referencing the owning entity in the
     * join table.
     *
     * @return the uppercase column member name.
     */
    public String ownerColumnMember() {

        return ownerColumn.toUpperCase(Locale.ROOT);
    }

    /**
     * Returns the jOOQ column member referencing the related entity in
     * the join table.
     *
     * @return the uppercase column member name.
     */
    public String targetColumnMember() {

        return targetColumn.toUpperCase(Locale.ROOT);
    }
}
