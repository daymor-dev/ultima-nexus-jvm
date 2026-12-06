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

package dev.daymor.ultimanexus.jvm.processor.common.migration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.SchemaModel;

/**
 * Assembles one table from the models of several entities of an inheritance
 * hierarchy, keeping the first occurrence of each column.
 *
 * <p>
 * A hierarchy's strategy decides which entity's columns end up in which
 * table: a single table absorbs every subtype's columns, a table per class
 * repeats every inherited one. The assembly is where those columns, and the
 * constraints and indexes that travel with them, are merged — so the
 * strategy decisions in {@link InheritanceLayout} stay free of the
 * bookkeeping.
 * </p>
 *
 * {@snippet :
 *
 * TableAssembly assembly = new TableAssembly(root.tableName());
 * assembly.own(root);
 * assembly.absorb(subtype);
 *
 * SchemaModel table = assembly.toModel(root);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class TableAssembly {

    /** The prefix of an index name. */
    private static final String INDEX_PREFIX = "idx_";

    /** The table being assembled, which every renamed index is named after. */
    private final String tableName;

    /** The columns, keyed by name so an inherited column is added once. */
    private final Map<String, SchemaModel.Column> columns = new LinkedHashMap<>();

    /** The relationship edges. */
    private final List<SchemaModel.Relationship> relationships = new ArrayList<>();

    /** The unique constraints. */
    private final List<SchemaModel.UniqueConstraint> uniqueConstraints = new ArrayList<>();

    /** The referential constraints. */
    private final List<SchemaModel.ForeignKey> foreignKeys = new ArrayList<>();

    /** The indexes. */
    private final List<SchemaModel.Index> indexes = new ArrayList<>();

    /** The table's check constraints. */
    private final List<SchemaModel.Check> checks = new ArrayList<>();

    /**
     * Starts assembling the named table.
     *
     * @param table the table being assembled.
     */
    TableAssembly(final String table) {

        this.tableName = table;
    }

    /**
     * Returns the model with a discriminator column right after its key.
     *
     * @param  model the root table.
     * @param  name  the discriminator column.
     * @param  type  the discriminator's SQL type.
     * @return       the root table carrying the discriminator.
     */
    static SchemaModel withDiscriminator(final SchemaModel model, final String name, final String type) {

        final List<SchemaModel.Column> withDiscriminator = new ArrayList<>(model.columns().size() + 1);
        model.columns().stream().filter(SchemaModel.Column::primaryKey).forEach(withDiscriminator::add);
        withDiscriminator.add(new SchemaModel.Column(name, type, false, false, false));
        model.columns().stream().filter(column -> !column.primaryKey()).forEach(withDiscriminator::add);
        return model.withColumns(withDiscriminator);
    }

    /**
     * Returns the model with its key referencing another table's key, deleted
     * with the row it references.
     *
     * @param  model       the subtype table.
     * @param  keyColumn   the key column of both tables.
     * @param  parentTable the referenced table.
     * @return             the subtype table carrying the reference.
     */
    static SchemaModel withParentKey(final SchemaModel model, final String keyColumn, final String parentTable) {

        final List<SchemaModel.ForeignKey> keys = new ArrayList<>(model.foreignKeys());
        keys.add(new SchemaModel.ForeignKey(keyColumn, parentTable, keyColumn, SchemaModel.OnDelete.CASCADE));
        return model.withForeignKeys(keys);
    }

    /**
     * Adds a column unless one of the same name is already present.
     *
     * @param column the column.
     */
    void addColumn(final SchemaModel.Column column) {

        columns.putIfAbsent(column.name(), column);
    }

    /**
     * Adds a framework-injected column an ancestor's table carries.
     *
     * @param special the injected column.
     */
    void addSpecial(final SpecialColumn special) {

        addColumn(new SchemaModel.Column(special.name(), special.sqlType(), special.nullable(), false, false,
            special.addDefault()));
    }

    /**
     * Adds every part of the table's own model.
     *
     * @param model the model whose table this is.
     */
    void own(final SchemaModel model) {

        model.columns().forEach(this::addColumn);
        relationships.addAll(model.relationships());
        uniqueConstraints.addAll(model.uniqueConstraints());
        foreignKeys.addAll(model.foreignKeys());
        indexes.addAll(model.indexes());
        checks.addAll(model.checks());
    }

    /**
     * Adds a subtype's columns to a table every subtype shares; each is
     * nullable, because rows of the other subtypes leave it empty.
     *
     * @param member the subtype's model.
     */
    void absorb(final SchemaModel member) {

        member.columns()
            .stream()
            .filter(column -> !column.primaryKey())
            .map(TableAssembly::nullable)
            .forEach(this::addColumn);
        relationships.addAll(member.relationships());
        uniqueConstraints.addAll(member.uniqueConstraints());
        foreignKeys.addAll(member.foreignKeys());
        indexes.addAll(member.indexes());
        // A shared table leaves a subtype's columns empty on the other subtypes' rows, and a CHECK passes on
        // NULL, so the subtype's check holds for every row of the table.
        checks.addAll(member.checks());
    }

    /**
     * Repeats an ancestor's columns and constraints in this table.
     *
     * <p>
     * Constraint and index names are schema-wide in PostgreSQL, so a copy
     * inherited from an ancestor table is renamed after this table, or its
     * creation collides with the original.
     * </p>
     *
     * @param ancestor the ancestor's model.
     */
    void inherit(final SchemaModel ancestor) {

        ancestor.columns().stream().filter(column -> !column.primaryKey()).forEach(this::addColumn);
        relationships.addAll(ancestor.relationships());
        foreignKeys.addAll(ancestor.foreignKeys());
        ancestor.uniqueConstraints().stream().map(TableAssembly::unnamed).forEach(uniqueConstraints::add);
        ancestor.indexes().stream().map(this::renamed).forEach(indexes::add);
        ancestor.checks().stream().map(TableAssembly::unnamed).forEach(checks::add);
    }

    /**
     * Returns the assembled table, carrying the base model's entity and table
     * names.
     *
     * @param  base the model whose table this is.
     * @return      the assembled table.
     */
    SchemaModel toModel(final SchemaModel base) {

        return new SchemaModel(base.entityName(), base.tableName(), List.copyOf(columns.values()), relationships,
            foreignKeys, new SchemaModel.Shape(uniqueConstraints, indexes, checks));
    }

    private static SchemaModel.Column nullable(final SchemaModel.Column column) {

        return new SchemaModel.Column(column.name(), column.sqlType(), true, false, column.foreignKey());
    }

    private static SchemaModel.UniqueConstraint unnamed(final SchemaModel.UniqueConstraint constraint) {

        return new SchemaModel.UniqueConstraint("", constraint.columns());
    }

    private static SchemaModel.Check unnamed(final SchemaModel.Check check) {

        return new SchemaModel.Check("", check.expression());
    }

    private SchemaModel.Index renamed(final SchemaModel.Index index) {

        return new SchemaModel.Index(INDEX_PREFIX + tableName + '_' + String.join("_", index.columns()),
            index.columns(), index.unique(), index.where());
    }
}
