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
import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.SchemaModel;
import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.SchemaModelFactory;
import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.TargetTables;

/**
 * Builds the model of an entity's own table as its persistence backend maps
 * it.
 *
 * <p>
 * The neutral model derives one column per field from the field's Java type.
 * The backend's {@link RelationalMapping} then corrects it: a composite key
 * replaces the single {@code id}, a column bound to a specific column type
 * (a JSON document, a duration, a key the database generates) takes that
 * type, and a collection kept in a table of its own leaves no column behind
 * — the backend never reads one there, and a stray column would only suggest
 * it does.
 * </p>
 *
 * {@snippet :
 *
 * SchemaModel table = MappedTable.of(metadata, mapping, targets);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class MappedTable {

    private MappedTable() {

        // Not instantiable
    }

    /**
     * Builds the entity's own table.
     *
     * @param  metadata the entity.
     * @param  mapping  what the backend maps the table to.
     * @param  targets  the table and key type of every referenceable entity.
     * @return          the table model.
     */
    static SchemaModel of(final EntityMetadata metadata, final RelationalMapping mapping, final TargetTables targets) {

        final SchemaModel model = SchemaModelFactory.from(metadata, targets);
        final List<SchemaModel.Column> columns = new ArrayList<>(model.columns().size());

        for (final SchemaModel.Column key: mapping.keyColumns()) {

            columns.add(retyped(key, mapping));
        }

        for (final SchemaModel.Column column: model.columns()) {

            if (!isReplaced(column, mapping)) {

                columns.add(retyped(column, mapping));
            }
        }
        return model.withColumns(columns);
    }

    private static boolean isReplaced(final SchemaModel.Column column, final RelationalMapping mapping) {

        return mapping.isCollectionField(column.name()) || column.primaryKey() && !mapping.primaryKey().isEmpty();
    }

    private static SchemaModel.Column retyped(final SchemaModel.Column column, final RelationalMapping mapping) {

        final String sqlType = mapping.columnTypes().get(column.name());

        if (sqlType == null) {

            return column;
        }
        return new SchemaModel.Column(column.name(), sqlType, column.nullable(), column.primaryKey(),
            column.foreignKey());
    }
}
