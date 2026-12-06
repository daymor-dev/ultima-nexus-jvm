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
import java.util.stream.Collectors;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.RelationalTenantColumn;

/**
 * Finds the unique constraints and indexes of an entity split across secondary tables that no single table can hold.
 *
 * <p>
 * {@link SecondaryTables} moves each constraint and index to the table that stores every column it names. One naming
 * columns of different tables fits none, so the declaration check refuses it before any table is laid out.
 * </p>
 *
 * {@snippet :
 *
 * List<String> refusals = SecondaryTableConstraints.unplaceable(metadata);
 * }
 *
 * @author Malcolm Rozé
 * @see    SecondaryTables
 * @since  0.9.0
 */
public final class SecondaryTableConstraints {

    /** A table set holding one table. */
    private static final int SINGLE = 1;

    private SecondaryTableConstraints() {

        // Not instantiable
    }

    /**
     * Returns why each unique constraint and index of the entity that no single table can hold is refused.
     *
     * <p>
     * A constraint or an index belongs to one table, so one naming fields stored in different tables (the owner table
     * and a secondary table, or two secondary tables) can be created in neither: the generated migration and mapping
     * would name a column the table does not have. Under row-level tenancy every unique leads with the tenant column,
     * which only the owner table has, so a unique on a field moved to a secondary table is such a constraint too.
     * </p>
     *
     * {@snippet :
     *
     * SecondaryTableConstraints.unplaceable(metadata).forEach(refusal -> environment.error(refusal, source));
     * }
     *
     * @param  metadata the entity.
     * @return          one refusal per such constraint or index, empty when every one fits a table.
     */
    public static List<String> unplaceable(final EntityMetadata metadata) {

        final List<PersistenceConfig.SecondaryTableDefinition> definitions
            = metadata.persistenceConfig().secondaryTables();

        if (definitions.isEmpty()) {

            return List.of();
        }
        final Map<String, String> tableByColumn = SecondaryTables.routedColumns(metadata, definitions);
        final List<String> refusals = new ArrayList<>();

        for (final PersistenceConfig.UniqueConstraintDefinition constraint: metadata.persistenceConfig()
            .uniqueConstraints()) {

            addUnplaceable(refusals, metadata, tableByColumn, describe("Unique constraint", constraint.name()),
                constraint.columns(), true);
        }

        for (final PersistenceConfig.IndexDefinition index: metadata.persistenceConfig().indexes()) {

            final String kind;

            if (index.unique()) {

                kind = "Unique index";
            } else {

                kind = "Index";
            }
            addUnplaceable(refusals, metadata, tableByColumn, describe(kind, index.name()), index.columns(),
                index.unique());
        }
        return List.copyOf(refusals);
    }

    private static void addUnplaceable(
        final List<String> refusals, final EntityMetadata metadata, final Map<String, String> tableByColumn,
        final String declaration, final List<String> declared, final boolean unique) {

        final List<String> columns;

        if (unique) {

            columns = RelationalTenantColumn.uniquePerTenant(metadata.tenantScope(), declared);
        } else {

            columns = declared;
        }
        final Map<String,
            List<String>> columnsByTable = columns.stream()
                .collect(Collectors.groupingBy(column -> tableOf(column, metadata, tableByColumn), LinkedHashMap::new,
                    Collectors.toList()));

        if (columnsByTable.size() == SINGLE) {

            return;
        }
        final String spread = String.join("; ",
            columnsByTable.entrySet()
                .stream()
                .map(entry -> entry.getKey() + ": " + String.join(", ", entry.getValue()))
                .toList());
        final String refusal = declaration
            + " ("
            + String.join(", ", columns)
            + ") of "
            + metadata.entitySimpleName()
            + " cannot be created: a constraint or index belongs to one table, and its columns are stored in "
            + columnsByTable.size()
            + " tables ("
            + spread
            + ").";

        if (columns.size() > declared.size() && fitsOneTable(declared, tableByColumn)) {

            refusals.add(refusal
                + " Under row-level @TenantScoped every unique leads with the tenant column, which "
                + "only the owner table '"
                + metadata.tableName()
                + "' has, so a unique field cannot be moved to a "
                + "secondary table with @InSecondaryTable. Keep the field in the owner table, or isolate tenants by "
                + "schema with @TenantScoped(strategy = \"SCHEMA\").");
        } else {

            refusals.add(refusal
                + " Store every field it names in the same table, choosing @InSecondaryTable "
                + "accordingly.");
        }
    }

    private static
        String tableOf(final String column, final EntityMetadata metadata, final Map<String, String> tableByColumn) {

        final String routed = tableByColumn.getOrDefault(SecondaryTables.columnKey(column), SecondaryTables.NOT_ROUTED);

        if (SecondaryTables.NOT_ROUTED.equals(routed)) {

            return metadata.tableName();
        }
        return routed;
    }

    private static boolean fitsOneTable(final List<String> columns, final Map<String, String> tableByColumn) {

        final Set<String> tables = new HashSet<>();

        for (final String column: columns) {

            tables.add(tableByColumn.getOrDefault(SecondaryTables.columnKey(column), SecondaryTables.NOT_ROUTED));
        }
        return tables.size() == SINGLE;
    }

    private static String describe(final String kind, final String name) {

        if (name.isEmpty()) {

            return kind;
        }
        return kind + " '" + name + "'";
    }
}
