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

package dev.daymor.ultimanexus.jvm.processor.java.jpa.schemacheck;

import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

/**
 * Maps one field of an entity to the columns and tables the persistence
 * provider expects for it.
 *
 * <p>
 * A scalar is a column of the owner's table, or of the secondary table its
 * {@code @Column(table)} names. An embedded value contributes its own fields'
 * columns. A to-one reference owning its foreign key is a column typed like
 * the referenced key; the inverse side of any relationship maps nothing. An
 * owning many-to-many — or a one-to-many owning neither a mapped-by side nor a
 * join column — is a join table of two reference columns, and an
 * element collection is a table referencing its owner, holding the element
 * and, for a list, its position. Names the mapping leaves to the provider
 * follow the provider's defaults under Spring Boot's naming: a collection or
 * join table is the owner's table and the field, a reference column is the
 * field and the referenced key.
 * </p>
 *
 * {@snippet :
 *
 * new FieldColumns(hierarchy, keys, snapshot).add(owner, field);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FieldColumns {

    /** The {@code table} member of {@code @Column} and {@code @JoinColumn}. */
    private static final String TABLE = "table";

    /** The {@code joinColumns} member of a join or collection table. */
    private static final String JOIN_COLUMNS = "joinColumns";

    /** The {@code inverseJoinColumns} member of a join table. */
    private static final String INVERSE_JOIN_COLUMNS = "inverseJoinColumns";

    /** The suffix of an order column the mapping leaves unnamed. */
    private static final String ORDER_SUFFIX = "_order";

    /** The size of a key made of one column, the only key a reference is checked against. */
    private static final int SINGLE_COLUMN = 1;

    /** The separator of a derived name. */
    private static final String SEPARATOR = "_";

    /** The column holding an element's position in an ordered collection. */
    private static final SchemaSnapshot.Column POSITION = JavaColumnTypes.column("integer", SqlTypeFamily.INTEGER);

    /** The generated types. */
    private final MappedHierarchy hierarchy;

    /** The key of every entity. */
    private final EntityKeys keys;

    /** The snapshot the columns are added to. */
    private final SchemaSnapshot.Builder snapshot;

    /**
     * Creates the mapper.
     *
     * @param hierarchy the generated types.
     * @param keys      the key of every entity.
     * @param snapshot  the snapshot to add columns to.
     */
    FieldColumns(final MappedHierarchy hierarchy, final EntityKeys keys, final SchemaSnapshot.Builder snapshot) {

        this.hierarchy = hierarchy;
        this.keys = keys;
        this.snapshot = snapshot;
    }

    /**
     * Adds the columns and tables a field maps to. Key fields are skipped:
     * the table they key adds them.
     *
     * @param owner the entity the field belongs to.
     * @param field the field.
     */
    void add(final OwnerTable owner, final FieldSpec field) {

        final List<AnnotationSpec> annotations = field.annotations;

        if (mapsNoColumnHere(annotations)) {

            return;
        }

        if (isToOne(annotations)) {

            addReference(owner, field);
        } else if (MappingAnnotations.has(annotations, MappingAnnotations.ONE_TO_MANY)) {

            addOneToMany(owner, field);
        } else if (MappingAnnotations.has(annotations, MappingAnnotations.MANY_TO_MANY)) {

            if (!isInverse(field, MappingAnnotations.MANY_TO_MANY)) {

                addLinkTable(owner, field);
            }
        } else if (MappingAnnotations.has(annotations, MappingAnnotations.ELEMENT_COLLECTION)) {

            addCollectionTable(owner, field);
        } else if (isEmbedded(field)) {

            hierarchy.persistentFieldsOf(field.type).forEach(member -> add(owner, member));
        } else {

            addScalar(owner, field);
        }
    }

    // A key is added by the table it keys, and a formula is a read-only expression with no column at all.
    private static boolean mapsNoColumnHere(final List<AnnotationSpec> annotations) {

        return MappingAnnotations.find(annotations, MappingAnnotations.FORMULA) != null
            || MappingAnnotations.has(annotations, MappingAnnotations.ID)
            || MappingAnnotations.has(annotations, MappingAnnotations.EMBEDDED_ID);
    }

    private static boolean isToOne(final List<AnnotationSpec> annotations) {

        return MappingAnnotations.has(annotations, MappingAnnotations.MANY_TO_ONE)
            || MappingAnnotations.has(annotations, MappingAnnotations.ONE_TO_ONE);
    }

    private boolean isEmbedded(final FieldSpec field) {

        return MappingAnnotations.has(field.annotations, MappingAnnotations.EMBEDDED)
            || hierarchy.isEmbeddable(field.type);
    }

    private void addScalar(final OwnerTable owner, final FieldSpec field) {

        final @Nullable AnnotationSpec column = MappingAnnotations.find(field.annotations, MappingAnnotations.COLUMN);
        final @Nullable String table = tableFor(owner, field, MappingAnnotations.string(column, TABLE));
        final SchemaSnapshot.@Nullable Column type = MappedColumnTypes.of(field.type, field.annotations);

        if (table == null) {

            return;
        }

        if (type == null) {

            snapshot.unresolved(owner.where(field.name)
                + " has type "
                + field.type
                + ", which the provider cannot store in a column unless the mapping declares a column type");
            return;
        }
        snapshot.column(table, EntityKeys.columnName(field), type);
    }

    private void addReference(final OwnerTable owner, final FieldSpec field) {

        if (isInverse(field, MappingAnnotations.MANY_TO_ONE) || isInverse(field, MappingAnnotations.ONE_TO_ONE)) {

            return;
        }
        final @Nullable KeyColumn target = singleKey(owner, field, field.type);
        final @Nullable AnnotationSpec join
            = MappingAnnotations.find(field.annotations, MappingAnnotations.JOIN_COLUMN);
        final @Nullable String table = tableFor(owner, field, MappingAnnotations.string(join, TABLE));

        if (target == null || table == null) {

            return;
        }
        snapshot.column(table,
            nameOr(MappingAnnotations.string(join, MappingAnnotations.NAME), field.name + SEPARATOR + target.name()),
            target.asReference());
    }

    // A one-to-many owning its foreign key keeps it in the target's table; one naming neither a mappedBy nor
    // a join column is stored in a join table, exactly like an owning many-to-many.
    private void addOneToMany(final OwnerTable owner, final FieldSpec field) {

        if (isInverse(field, MappingAnnotations.ONE_TO_MANY)) {

            return;
        }
        final @Nullable AnnotationSpec join
            = MappingAnnotations.find(field.annotations, MappingAnnotations.JOIN_COLUMN);

        if (join == null) {

            addLinkTable(owner, field);
            return;
        }
        final @Nullable KeyColumn ownerKey = singleKey(owner, field, owner.entity());
        final TypeName target = elementOf(field.type);

        if (ownerKey != null && hierarchy.isEntity(target)) {

            snapshot.column(hierarchy.tableOf(MappedHierarchy.rawClass(target)),
                PhysicalNames.physical(MappingAnnotations.string(join, MappingAnnotations.NAME)),
                ownerKey.asReference());
        }
    }

    private void addLinkTable(final OwnerTable owner, final FieldSpec field) {

        final @Nullable KeyColumn ownerKey = singleKey(owner, field, owner.entity());
        final @Nullable KeyColumn targetKey = singleKey(owner, field, elementOf(field.type));

        if (ownerKey == null || targetKey == null) {

            return;
        }
        final @Nullable AnnotationSpec joinTable
            = MappingAnnotations.find(field.annotations, MappingAnnotations.JOIN_TABLE);
        final String table = nameOr(MappingAnnotations.string(joinTable, MappingAnnotations.NAME),
            owner.table() + SEPARATOR + field.name);
        snapshot.column(table, nameOr(MappingAnnotations.nestedName(joinTable, JOIN_COLUMNS),
            owner.entity().simpleName() + SEPARATOR + ownerKey.name()), ownerKey.asReference());
        snapshot.column(table, nameOr(MappingAnnotations.nestedName(joinTable, INVERSE_JOIN_COLUMNS),
            field.name + SEPARATOR + targetKey.name()), targetKey.asReference());
    }

    private void addCollectionTable(final OwnerTable owner, final FieldSpec field) {

        final @Nullable KeyColumn ownerKey = singleKey(owner, field, owner.entity());

        if (ownerKey == null) {

            return;
        }
        final @Nullable AnnotationSpec collectionTable
            = MappingAnnotations.find(field.annotations, MappingAnnotations.COLLECTION_TABLE);
        final String table = nameOr(MappingAnnotations.string(collectionTable, MappingAnnotations.NAME),
            owner.table() + SEPARATOR + field.name);
        snapshot.column(table, nameOr(MappingAnnotations.nestedName(collectionTable, JOIN_COLUMNS),
            owner.entity().simpleName() + SEPARATOR + ownerKey.name()), ownerKey.asReference());
        final TypeName element = elementOf(field.type);

        if (hierarchy.isEmbeddable(element)) {

            final OwnerTable elementOwner
                = new OwnerTable(owner.entity(), PhysicalNames.physical(table), List.of(), owner.secondaryTables());
            hierarchy.persistentFieldsOf(element).forEach(member -> add(elementOwner, member));
        } else {

            addElementColumn(owner, field, table, element);
        }
        final @Nullable AnnotationSpec order
            = MappingAnnotations.find(field.annotations, MappingAnnotations.ORDER_COLUMN);

        if (order != null) {

            snapshot.column(table,
                nameOr(MappingAnnotations.string(order, MappingAnnotations.NAME), field.name + ORDER_SUFFIX), POSITION);
        }
    }

    private void addElementColumn(
        final OwnerTable owner, final FieldSpec field, final String table, final TypeName element) {

        final SchemaSnapshot.@Nullable Column type = MappedColumnTypes.of(element, field.annotations);

        if (type == null) {

            snapshot.unresolved(owner.where(field.name)
                + " holds elements of type "
                + element
                + ", which the provider cannot store in a column");
            return;
        }
        snapshot.column(table, EntityKeys.columnName(field), type);
    }

    // A type outside the added ones — a hand-written entity — is not part of the view: its key is unknown,
    // so the reference is left unchecked rather than reported.
    private @Nullable KeyColumn singleKey(final OwnerTable owner, final FieldSpec field, final TypeName entity) {

        if (hierarchy.specOf(entity) == null) {

            return null;
        }
        final List<KeyColumn> key = keys.of(entity);

        if (key.size() != SINGLE_COLUMN) {

            snapshot.unresolved(owner.where(field.name)
                + " references "
                + entity
                + ", which is not a generated entity with a single-column key");
            return null;
        }
        return key.getFirst();
    }

    // A column routed to a table the entity does not declare fails the provider's mapping at startup, so it is
    // reported rather than placed in a table that would make the two sides agree by accident.
    private @Nullable String tableFor(final OwnerTable owner, final FieldSpec field, final String declared) {

        if (declared.isEmpty()) {

            return owner.table();
        }
        final String table = SchemaSnapshot.identifier(PhysicalNames.physical(declared));

        if (!owner.secondaryTables().contains(table)) {

            snapshot.unresolved(owner.where(field.name)
                + " is mapped to table "
                + declared
                + ", which "
                + owner.entity().simpleName()
                + " does not declare as a secondary table");
            return null;
        }
        return table;
    }

    private static boolean isInverse(final FieldSpec field, final ClassName relationship) {

        return !MappingAnnotations
            .string(MappingAnnotations.find(field.annotations, relationship), MappingAnnotations.MAPPED_BY)
            .isEmpty();
    }

    private static String nameOr(final String declared, final String derived) {

        if (declared.isEmpty()) {

            return PhysicalNames.physical(derived);
        }
        return PhysicalNames.physical(declared);
    }

    private static TypeName elementOf(final TypeName type) {

        if (type.withoutAnnotations() instanceof final ParameterizedTypeName parameterized) {

            return parameterized.typeArguments.getLast().withoutAnnotations();
        }
        return type;
    }
}
