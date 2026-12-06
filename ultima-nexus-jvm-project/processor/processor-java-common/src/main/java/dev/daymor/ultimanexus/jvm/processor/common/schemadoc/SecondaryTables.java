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

package dev.daymor.ultimanexus.jvm.processor.common.schemadoc;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.squareup.javapoet.AnnotationSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.AnnotationSpecs;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.SqlIdentifiers;

/**
 * Splits an entity's table into the owner table and the secondary tables
 * the entity declares.
 *
 * <p>
 * A field marked {@code @InSecondaryTable("x")} is mapped to a column of
 * table {@code x}, not of the owner table, so the migration has to create
 * that table and move the column there — otherwise the persistence provider
 * reads a table that does not exist. Each secondary table is keyed by the
 * declared {@code pkJoinColumn}, or by the owner's key column name when none
 * is declared, and that key references the owner row. The same split lays
 * out the migration and the schema documentation, so both show the tables
 * the provider reads. A field routed to a table the entity does not declare
 * is refused at compile time; the split leaves its column in the owner table.
 * </p>
 *
 * {@snippet :
 *
 * List<SchemaModel> tables = SecondaryTables.split(ownerTable, metadata);
 * // tables.getFirst() is the owner table, the rest are its secondary tables
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SecondaryTables {

    /** The table of a column, constraint, or index that stays in the owner table. */
    static final String NOT_ROUTED = "";

    /** The entity-name suffix distinguishing a secondary-table model. */
    private static final String SECONDARY_ENTITY_SUFFIX = "SecondaryTable";

    /** The size of a key or routing that names exactly one column or table. */
    private static final int SINGLE = 1;

    /** The word separator of a SQL table name. */
    private static final String WORD_SEPARATOR = "_";

    private SecondaryTables() {

        // Not instantiable
    }

    /**
     * Returns the owner table without the columns routed to a secondary
     * table, followed by one table per declared secondary table, in
     * declaration order.
     *
     * {@snippet :
     *
     * List<SchemaModel> tables = SecondaryTables.split(ownerTable, metadata);
     * }
     *
     * @param  owner    the entity's laid-out table.
     * @param  metadata the entity.
     * @return          the owner table alone when the entity declares no
     *                  secondary table, otherwise the owner table followed by
     *                  its secondary tables.
     */
    public static List<SchemaModel> split(final SchemaModel owner, final EntityMetadata metadata) {

        final List<PersistenceConfig.SecondaryTableDefinition> definitions
            = metadata.persistenceConfig().secondaryTables();

        if (definitions.isEmpty()) {

            return List.of(owner);
        }
        final Map<String, String> tableByColumn = routedColumns(metadata, definitions);
        final List<SchemaModel> tables = new ArrayList<>(definitions.size() + 1);
        tables.add(withoutRouted(owner, tableByColumn));

        for (final PersistenceConfig.SecondaryTableDefinition definition: definitions) {

            tables.add(secondaryTable(owner, metadata.entitySimpleName(), definition, tableByColumn));
        }
        return tables;
    }

    /**
     * Returns the entry names of every secondary table the entity declares.
     *
     * {@snippet :
     *
     * List<String> names = SecondaryTables.entityNames(employeeMetadata);
     * }
     *
     * @param  metadata the entity declaring the tables.
     * @return          the entry names, in declaration order.
     */
    public static List<String> entityNames(final EntityMetadata metadata) {

        return metadata.persistenceConfig()
            .secondaryTables()
            .stream()
            .map(definition -> entityName(metadata.entitySimpleName(), definition))
            .toList();
    }

    /**
     * Returns the name a secondary table's migration entry is keyed by.
     *
     * {@snippet :
     *
     * String name = SecondaryTables.entityName("Employee",
     *     new PersistenceConfig.SecondaryTableDefinition("employee_details", "employee_id"));
     * }
     *
     * @param  ownerEntity the simple name of the entity declaring the table.
     * @param  definition  the secondary table.
     * @return             the entry name.
     */
    public static
        String entityName(final String ownerEntity, final PersistenceConfig.SecondaryTableDefinition definition) {

        final StringBuilder name = new StringBuilder(ownerEntity);

        for (final String word: definition.name().split(WORD_SEPARATOR)) {

            name.append(NamingConventions.capitalize(word));
        }
        return name.append(SECONDARY_ENTITY_SUFFIX).toString();
    }

    static Map<String, String> routedColumns(
        final EntityMetadata metadata, final List<PersistenceConfig.SecondaryTableDefinition> definitions) {

        final Set<String> declared = new HashSet<>();
        definitions.forEach(definition -> declared.add(definition.name()));
        final Map<String, String> tableByColumn = new LinkedHashMap<>();

        for (final PropertyDescriptor property: metadata.properties()) {

            if (property.isRelationship() || property.isEmbeddable() || property.isAutoEmbeddable()) {

                continue;
            }

            for (final AnnotationSpec annotation: property.annotations()) {

                if (AnnotationSpecs.hasSimpleName(annotation, ProcessorClassNames.FRAMEWORK_IN_SECONDARY_TABLE)
                    && declared.contains(AnnotationSpecs.stringValue(annotation))) {

                    tableByColumn.put(columnKey(property.fieldName()), AnnotationSpecs.stringValue(annotation));
                }
            }
        }
        return tableByColumn;
    }

    private static SchemaModel withoutRouted(final SchemaModel owner, final Map<String, String> tableByColumn) {

        final List<SchemaModel.Column> columns = new ArrayList<>(owner.columns().size());

        for (final SchemaModel.Column column: owner.columns()) {

            if (!tableByColumn.containsKey(columnKey(column.name()))) {

                columns.add(column);
            }
        }
        return new SchemaModel(owner.entityName(), owner.tableName(), columns, owner.relationships(),
            uniqueConstraintsIn(NOT_ROUTED, owner, tableByColumn), owner.foreignKeys(),
            indexesIn(NOT_ROUTED, owner, tableByColumn));
    }

    private static SchemaModel secondaryTable(
        final SchemaModel owner, final String ownerEntity, final PersistenceConfig.SecondaryTableDefinition definition,
        final Map<String, String> tableByColumn) {

        final List<SchemaModel.Column> ownerKey
            = owner.columns().stream().filter(SchemaModel.Column::primaryKey).toList();
        final List<SchemaModel.Column> columns = new ArrayList<>();
        final List<SchemaModel.ForeignKey> foreignKeys = new ArrayList<>(1);

        if (ownerKey.size() == SINGLE) {

            final SchemaModel.Column key = ownerKey.getFirst();
            final String keyColumn = keyColumnOf(definition, key);
            columns.add(new SchemaModel.Column(keyColumn, key.referenceSqlType(), false, true, true));

            // A secondary row is part of its owner's row, so it goes with it — the same cascade a
            // joined subtype's row and a link-table row get from the row they belong to.
            foreignKeys.add(
                new SchemaModel.ForeignKey(keyColumn, owner.tableName(), key.name(), SchemaModel.OnDelete.CASCADE));
        } else {

            ownerKey.forEach(
                key -> columns.add(new SchemaModel.Column(key.name(), key.referenceSqlType(), false, true, true)));
        }

        for (final SchemaModel.Column column: owner.columns()) {

            if (definition.name().equals(tableByColumn.get(columnKey(column.name())))) {

                columns.add(new SchemaModel.Column(column.name(), column.sqlType(), column.nullable(), false,
                    column.foreignKey()));
            }
        }
        return new SchemaModel(entityName(ownerEntity, definition), definition.name(), columns, List.of(),
            uniqueConstraintsIn(definition.name(), owner, tableByColumn), foreignKeys,
            indexesIn(definition.name(), owner, tableByColumn));
    }

    private static List<SchemaModel.UniqueConstraint> uniqueConstraintsIn(
        final String table, final SchemaModel owner, final Map<String, String> tableByColumn) {

        return owner.uniqueConstraints()
            .stream()
            .filter(constraint -> table.equals(routedTableOf(constraint.columns(), tableByColumn)))
            .toList();
    }

    private static List<SchemaModel.Index> indexesIn(
        final String table, final SchemaModel owner, final Map<String, String> tableByColumn) {

        return owner.indexes()
            .stream()
            .filter(index -> table.equals(routedTableOf(index.columns(), tableByColumn)))
            .toList();
    }

    // A constraint or index moves only when every column it names moved to the same table. One spanning
    // two tables fits neither; the declaration check refuses it (SecondaryTableConstraints) before any table is laid
    // out.
    private static String routedTableOf(final List<String> columns, final Map<String, String> tableByColumn) {

        final Set<String> tables = new HashSet<>();

        for (final String column: columns) {

            tables.add(tableByColumn.getOrDefault(columnKey(column), NOT_ROUTED));
        }

        if (tables.size() == SINGLE) {

            return tables.iterator().next();
        }
        return NOT_ROUTED;
    }

    private static String keyColumnOf(
        final PersistenceConfig.SecondaryTableDefinition definition, final SchemaModel.Column ownerKey) {

        if (definition.pkJoinColumn().isEmpty()) {

            return ownerKey.name();
        }
        return definition.pkJoinColumn();
    }

    // Declarations name a column either by its field name or by its SQL name; both render to
    // the same snake-case identifier, which is what identifies the column.
    static String columnKey(final String name) {

        return SqlIdentifiers.toSnakeCase(name);
    }
}
