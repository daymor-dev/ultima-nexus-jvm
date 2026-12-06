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

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

/**
 * Reads the tables, columns, and sequences a set of generated JPA types
 * expects the database to hold — the schema the persistence provider
 * validates at startup.
 *
 * <p>
 * Every generated type the mapping is made of is added: the entities, their
 * embeddables, and their composite keys. A strongly-typed identifier's wrapper
 * is generated as raw source rather than a type specification, so its single
 * column is registered with {@link #addKeyWrapper}. The reader then applies
 * what the provider applies: each entity's table from its inheritance
 * strategy, its key, the discriminator a hierarchy root declares, the flag
 * column of a soft-deleted entity, its secondary tables, the columns and
 * tables of every field, and the sequence its identifier is drawn from.
 * </p>
 *
 * <p>
 * A declaration the reader cannot turn into a column — an attribute type
 * with no column, a reference to an added entity without a single-column
 * key, a column routed to an undeclared secondary table — is recorded as
 * {@linkplain SchemaSnapshot#unresolved() unresolved}, so a comparison reports
 * it instead of passing over it. What lies outside the added types — a
 * reference to a hand-written entity, a subtype whose generated parent was not
 * added — is not part of the view and is left unchecked rather than guessed.
 * </p>
 *
 * {@snippet :
 *
 * SchemaSnapshot mapped = new MappedSchemaReader().add(companyEntityFile).add(departmentEntityFile).read();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class MappedSchemaReader {

    /** The column a hierarchy's discriminator is stored in when unnamed. */
    private static final String DEFAULT_DISCRIMINATOR = "dtype";

    /** The column type of a string discriminator. */
    private static final SchemaSnapshot.Column DISCRIMINATOR
        = JavaColumnTypes.column("varchar(31)", SqlTypeFamily.TEXT);

    /** The flag column a soft-deleted entity is filtered by when unnamed. */
    private static final String DEFAULT_DELETED = "deleted";

    /** The flag column a soft delete tracking active rows is filtered by when unnamed. */
    private static final String DEFAULT_ACTIVE = "active";

    /** The soft-delete strategy flagging active rows. */
    private static final String ACTIVE = "ACTIVE";

    /** The soft-delete strategy recording when a row was deleted. */
    private static final String TIMESTAMP = "TIMESTAMP";

    /** The {@code columnName} member of the soft-delete annotation. */
    private static final String COLUMN_NAME = "columnName";

    /** The {@code pkJoinColumns} member of {@code @SecondaryTable}. */
    private static final String PK_JOIN_COLUMNS = "pkJoinColumns";

    /** The generation strategy drawing identifiers from a sequence. */
    private static final String SEQUENCE = "SEQUENCE";

    /** The generation strategy the provider chooses for the identifier type. */
    private static final String AUTO = "AUTO";

    /** The allocation size a sequence generator reserves when unnamed. */
    private static final long DEFAULT_ALLOCATION = 50L;

    /** The suffix of the sequence the provider names after an entity. */
    private static final String IMPLICIT_SEQUENCE_SUFFIX = "_SEQ";

    /** The column of a soft delete flagging rows. */
    private static final SchemaSnapshot.Column FLAG = JavaColumnTypes.column("boolean", SqlTypeFamily.BOOLEAN);

    /** The column of a soft delete recording the deletion time. */
    private static final SchemaSnapshot.Column DELETED_AT
        = JavaColumnTypes.column("timestamp(6)", SqlTypeFamily.TIMESTAMP);

    /** Every added type, by name, in the order it was added. */
    private final Map<ClassName, TypeSpec> types = new LinkedHashMap<>();

    /** The column of every registered key wrapper, by wrapper type. */
    private final Map<ClassName, KeyColumn> keyWrappers = new LinkedHashMap<>();

    /**
     * Adds a generated type: an entity, a mapped superclass, an embeddable,
     * or a composite key. Any other type maps no table and is ignored, so
     * every file a generator emits can be offered.
     *
     * {@snippet :
     *
     * reader.add(companyEntityFile);
     * }
     *
     * @param  file the generated source file.
     * @return      this reader.
     */
    public MappedSchemaReader add(final JavaFile file) {

        final List<AnnotationSpec> annotations = file.typeSpec.annotations;

        if (MappingAnnotations.has(annotations, MappingAnnotations.ENTITY)
            || MappingAnnotations.has(annotations, MappingAnnotations.MAPPED_SUPERCLASS)
            || MappingAnnotations.has(annotations, MappingAnnotations.EMBEDDABLE)) {

            types.put(ClassName.get(file.packageName, file.typeSpec.name), file.typeSpec);
        }
        return this;
    }

    /**
     * Registers the single column of a strongly-typed identifier's wrapper,
     * which is generated as raw source.
     *
     * {@snippet :
     *
     * reader.addKeyWrapper(ClassName.get("com.example", "CompanyIdEmbeddable"), "id", ClassName.get(UUID.class));
     * }
     *
     * @param  wrapper   the wrapper type an entity's {@code @EmbeddedId}
     *                   declares.
     * @param  column    the column the wrapper's value is stored in.
     * @param  valueType the type of the wrapped value.
     * @return           this reader.
     */
    public MappedSchemaReader addKeyWrapper(final ClassName wrapper, final String column, final TypeName valueType) {

        final SchemaSnapshot.@Nullable Column type = JavaColumnTypes.of(valueType);
        final SchemaSnapshot.Column resolved;

        if (type == null) {

            resolved = JavaColumnTypes.column(valueType.toString(), SqlTypeFamily.OTHER);
        } else {

            resolved = type;
        }
        keyWrappers.put(wrapper, new KeyColumn(PhysicalNames.physical(column), resolved));
        return this;
    }

    /**
     * Returns the schema the added types expect.
     *
     * {@snippet :
     *
     * SchemaSnapshot mapped = reader.read();
     * }
     *
     * @return the expected tables, columns, and sequences.
     */
    public SchemaSnapshot read() {

        final MappedHierarchy hierarchy = new MappedHierarchy(types, keyWrappers);
        final EntityKeys keys = new EntityKeys(hierarchy);
        final SchemaSnapshot.Builder snapshot = SchemaSnapshot.builder();
        final FieldColumns fields = new FieldColumns(hierarchy, keys, snapshot);

        for (final ClassName entity: hierarchy.entities()) {

            readEntity(hierarchy, keys, fields, snapshot, entity);
        }
        return snapshot.build();
    }

    private static void readEntity(
        final MappedHierarchy hierarchy, final EntityKeys keys, final FieldColumns fields,
        final SchemaSnapshot.Builder snapshot, final ClassName entity) {

        final String table = hierarchy.tableOf(entity);
        final List<KeyColumn> key = keys.of(entity);
        final List<AnnotationSpec> annotations = hierarchy.annotationsOf(entity);
        snapshot.table(table);

        if (key.isEmpty()) {

            snapshot.unresolved("entity " + entity.simpleName() + " declares no key a column can hold");
        }

        if (hierarchy.hasEntityParent(entity)) {

            addSubtypeKey(snapshot, table, key, hierarchy.strategyOf(entity));
        } else {

            key.forEach(column -> snapshot.column(table, column.name(), column.column()));
            addDiscriminator(snapshot, table, annotations, hierarchy.strategyOf(entity));
            addSoftDelete(snapshot, table, annotations);
            addSequence(hierarchy, snapshot, entity, key);
        }
        final Set<String> secondaryTables = addSecondaryTables(snapshot, annotations, key);
        final OwnerTable owner = new OwnerTable(entity, table, key, secondaryTables);

        for (final FieldSpec field: hierarchy.fieldsOf(entity)) {

            fields.add(owner, field);
        }
    }

    // A single-table subtype shares its root's key; a joined subtype's key references its parent row; a subtype
    // with a complete table of its own carries the key exactly as the root declares it.
    private static void addSubtypeKey(
        final SchemaSnapshot.Builder snapshot, final String table, final List<KeyColumn> key, final String strategy) {

        if (MappedHierarchy.JOINED.equals(strategy)) {

            key.forEach(column -> snapshot.column(table, column.name(), column.asReference()));
        } else if (MappedHierarchy.TABLE_PER_CLASS.equals(strategy)) {

            key.forEach(column -> snapshot.column(table, column.name(), column.column()));
        }
    }

    // The provider reads a discriminator only where the hierarchy shares or joins tables: a table per
    // concrete class identifies each row's type by the table it is in.
    private static void addDiscriminator(
        final SchemaSnapshot.Builder snapshot, final String table, final List<AnnotationSpec> annotations,
        final String strategy) {

        final @Nullable AnnotationSpec discriminator
            = MappingAnnotations.find(annotations, MappingAnnotations.DISCRIMINATOR_COLUMN);

        if (discriminator == null || MappedHierarchy.TABLE_PER_CLASS.equals(strategy)) {

            return;
        }
        final String name = MappingAnnotations.string(discriminator, MappingAnnotations.NAME);

        if (name.isEmpty()) {

            snapshot.column(table, DEFAULT_DISCRIMINATOR, DISCRIMINATOR);
        } else {

            snapshot.column(table, PhysicalNames.physical(name), DISCRIMINATOR);
        }
    }

    private static void addSoftDelete(
        final SchemaSnapshot.Builder snapshot, final String table, final List<AnnotationSpec> annotations) {

        final @Nullable AnnotationSpec softDelete
            = MappingAnnotations.find(annotations, MappingAnnotations.SOFT_DELETE);

        if (softDelete == null) {

            return;
        }
        final String strategy = MappingAnnotations.constant(softDelete, EntityKeys.STRATEGY);
        final String declared = MappingAnnotations.string(softDelete, COLUMN_NAME);
        final String name;

        if (declared.isEmpty()) {

            name = defaultFlagColumn(strategy);
        } else {

            name = declared;
        }

        if (TIMESTAMP.equals(strategy)) {

            snapshot.column(table, PhysicalNames.physical(name), DELETED_AT);
        } else {

            snapshot.column(table, PhysicalNames.physical(name), FLAG);
        }
    }

    private static String defaultFlagColumn(final String strategy) {

        if (ACTIVE.equals(strategy)) {

            return DEFAULT_ACTIVE;
        }
        return DEFAULT_DELETED;
    }

    private static Set<String> addSecondaryTables(
        final SchemaSnapshot.Builder snapshot, final List<AnnotationSpec> annotations, final List<KeyColumn> key) {

        final Set<String> tables = new LinkedHashSet<>();

        for (final AnnotationSpec secondary: MappingAnnotations.findAll(annotations,
            MappingAnnotations.SECONDARY_TABLE)) {

            final String table = PhysicalNames.physical(MappingAnnotations.string(secondary, MappingAnnotations.NAME));
            final String joinColumn = MappingAnnotations.nestedName(secondary, PK_JOIN_COLUMNS);
            tables.add(SchemaSnapshot.identifier(table));
            snapshot.table(table);

            for (final KeyColumn column: key) {

                final String name;

                if (joinColumn.isEmpty() || key.size() != 1) {

                    name = column.name();
                } else {

                    name = PhysicalNames.physical(joinColumn);
                }
                snapshot.column(table, name, column.asReference());
            }
        }
        return tables;
    }

    // Only a numeric identifier the provider draws from a sequence reads one: SEQUENCE always, and AUTO when the
    // identifier is a number — a UUID under AUTO is generated in memory.
    private static void addSequence(
        final MappedHierarchy hierarchy, final SchemaSnapshot.Builder snapshot, final ClassName entity,
        final List<KeyColumn> key) {

        final @Nullable FieldSpec keyField = hierarchy.keys().first(entity);

        if (keyField == null || key.size() != 1) {

            return;
        }
        final @Nullable AnnotationSpec generated
            = MappingAnnotations.find(keyField.annotations, MappingAnnotations.GENERATED_VALUE);

        if (generated == null) {

            return;
        }
        final String strategy = MappingAnnotations.constant(generated, EntityKeys.STRATEGY);
        final boolean chosenByProvider = strategy.isEmpty() || AUTO.equals(strategy);

        if (SEQUENCE.equals(strategy) || chosenByProvider && isNumeric(key.getFirst().column().family())) {

            addGeneratorSequence(snapshot, entity, keyField, MappingAnnotations.string(generated, "generator"));
        }
    }

    private static void addGeneratorSequence(
        final SchemaSnapshot.Builder snapshot, final ClassName entity, final FieldSpec keyField,
        final String generator) {

        final @Nullable AnnotationSpec sequence
            = MappingAnnotations.find(keyField.annotations, MappingAnnotations.SEQUENCE_GENERATOR);

        if (sequence == null) {

            final String name;

            if (generator.isEmpty()) {

                name = entity.simpleName() + IMPLICIT_SEQUENCE_SUFFIX;
            } else {

                name = generator;
            }
            snapshot.sequence(PhysicalNames.physical(name), DEFAULT_ALLOCATION);
            return;
        }
        final String declared = MappingAnnotations.string(sequence, "sequenceName");
        final String name;

        if (declared.isEmpty()) {

            name = MappingAnnotations.string(sequence, MappingAnnotations.NAME);
        } else {

            name = declared;
        }
        snapshot.sequence(PhysicalNames.physical(name), allocationOf(sequence));
    }

    private static long allocationOf(final AnnotationSpec sequence) {

        final String declared = MappingAnnotations.raw(sequence, "allocationSize");

        if (declared.isEmpty()) {

            return DEFAULT_ALLOCATION;
        }

        try {

            return Long.parseLong(declared);
        } catch (final NumberFormatException expression) {

            return DEFAULT_ALLOCATION;
        }
    }

    private static boolean isNumeric(final SqlTypeFamily family) {

        return family == SqlTypeFamily.BIGINT || family == SqlTypeFamily.INTEGER || family == SqlTypeFamily.SMALLINT;
    }
}
