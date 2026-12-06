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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ForeignKeyColumns;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.RelationalTenantColumn;

/**
 * Derives a table's referential constraints and its indexes from the entity.
 *
 * <p>
 * Separate from the columns because the two answer different questions and need
 * different inputs: a column is decided by the property alone, while a foreign
 * key needs the target's table name — which only a whole-round lookup supplies —
 * and an index needs to know which of the entity's fields became foreign-key
 * columns.
 * </p>
 *
 * {@snippet :
 *
 * List<SchemaModel.ForeignKey> keys = TableConstraints.foreignKeysOf(metadata, tableNames, keyColumns);
 *
 * List<SchemaModel.Index> indexes = TableConstraints.indexesOf(metadata, keys);
 * }
 *
 * @author Malcolm Rozé
 * @see    SchemaModelFactory
 * @since  0.9.0
 */
final class TableConstraints {

    /** The prefix a derived index name carries. */
    private static final String INDEX_PREFIX = "idx_";

    private TableConstraints() {

        // Not instantiable
    }

    /**
     * The referential constraints the entity's to-one relationships imply.
     *
     * <p>
     * An optional reference clears on delete rather than refusing it: a track
     * whose album is deleted is still a track. A mandatory one restricts, because
     * the alternative is either an orphan the model forbids or a cascade the
     * author did not ask for.
     * </p>
     *
     * @param  metadata   the entity.
     * @param  targetable resolves a target entity's simple name to its table name.
     * @param  keyColumn  resolves a target entity's simple name to the key column
     *                    a reference joins on.
     * @return            the constraints, empty when nothing is referenced.
     */
    static List<SchemaModel.ForeignKey> foreignKeysOf(
        final EntityMetadata metadata, final Function<String, @Nullable String> targetable,
        final Function<String, String> keyColumn) {

        final List<SchemaModel.ForeignKey> keys = new ArrayList<>();

        for (final PropertyDescriptor property: metadata.properties()) {

            addForeignKey(keys, property, targetable, keyColumn);
        }
        return List.copyOf(keys);
    }

    /**
     * The indexes the table needs: the ones the entity declared, plus one per
     * foreign-key column.
     *
     * <p>
     * The declared ones come first so a foreign key an author already named is not
     * indexed twice. PostgreSQL creates an index on the referenced side of a
     * constraint and not on the referencing side, so every remaining foreign-key
     * column needs one — without it every lookup by that column, which is what a
     * sub-resource read and a cascade check both are, is a sequential scan.
     * </p>
     *
     * @param  metadata    the entity.
     * @param  foreignKeys the constraints already resolved.
     * @return             the indexes, without duplicates.
     */
    static List<SchemaModel.Index> indexesOf(
        final EntityMetadata metadata, final List<SchemaModel.ForeignKey> foreignKeys) {

        final Map<String, SchemaModel.Index> byColumns = new LinkedHashMap<>();

        for (final SchemaModel.Index declared: declaredIndexes(metadata)) {

            byColumns.put(String.join(",", declared.columns()), declared);
        }

        final String prefix = INDEX_PREFIX + metadata.tableName() + '_';

        for (final SchemaModel.ForeignKey key: foreignKeys) {

            byColumns.computeIfAbsent(key.column(), column -> indexOn(prefix, column));
        }
        return List.copyOf(byColumns.values());
    }

    private static SchemaModel.Index indexOn(final String prefix, final String column) {

        return SchemaModel.Index.of(prefix + column, List.of(column));
    }

    private static void addForeignKey(
        final List<SchemaModel.ForeignKey> sink, final PropertyDescriptor property,
        final Function<String, @Nullable String> targetable, final Function<String, String> keyColumn) {

        if (!property.isRelationship() || !property.relationship().isToOne()) {

            return;
        }
        final String target = property.relationship().targetSourceType().simpleName();
        final String targetTable = targetable.apply(target);

        if (targetTable == null) {

            return;
        }
        final SchemaModel.OnDelete onDelete;

        if (property.isNullable()) {

            onDelete = SchemaModel.OnDelete.SET_NULL;
        } else {

            onDelete = SchemaModel.OnDelete.RESTRICT;
        }
        sink.add(
            new SchemaModel.ForeignKey(ForeignKeyColumns.of(property), targetTable, keyColumn.apply(target), onDelete));
    }

    private static List<SchemaModel.Index> declaredIndexes(final EntityMetadata metadata) {

        final List<PersistenceConfig.IndexDefinition> declared = metadata.persistence().config().indexes();
        final List<SchemaModel.Index> indexes = new ArrayList<>(declared.size());

        for (final PersistenceConfig.IndexDefinition index: declared) {

            final List<String> columns = indexedColumns(metadata, index.columns());
            final String name = indexName(metadata, index.name(), columns);
            final List<String> spanned;

            if (index.unique()) {

                spanned = RelationalTenantColumn.uniquePerTenant(metadata.tenantScope(), columns);
            } else {

                spanned = columns;
            }
            indexes.add(new SchemaModel.Index(name, spanned, index.unique(), index.where()));
        }
        return indexes;
    }

    /**
     * Maps the field names an index declares onto the columns they actually are.
     *
     * <p>
     * A declared index names FIELDS, because that is what the author wrote it on,
     * and a relationship field is not a column: {@code @Indexed} on
     * {@code Track track} indexes {@code track_id}, the foreign key it became. An
     * index naming the field would reference a column that does not exist and fail
     * the migration it was meant to speed up.
     * </p>
     *
     * @param  metadata the entity, which knows which fields are relationships.
     * @param  declared the field names the index carries.
     * @return          the column names.
     */
    private static List<String> indexedColumns(final EntityMetadata metadata, final List<String> declared) {

        final List<String> columns = new ArrayList<>(declared.size());

        for (final String field: declared) {

            columns.add(columnFor(metadata, field));
        }
        return columns;
    }

    private static String columnFor(final EntityMetadata metadata, final String field) {

        for (final PropertyDescriptor property: metadata.properties()) {

            if (property.fieldName().equals(field) && property.isRelationship() && property.relationship().isToOne()) {

                return ForeignKeyColumns.of(property);
            }
        }
        return field;
    }

    // An unnamed index is legal on a JPA @Table(indexes = ...), where the provider derives one, and is
    // not legal in CREATE INDEX, which needs a name to create anything at all.
    private static String indexName(final EntityMetadata metadata, final String declared, final List<String> columns) {

        if (!declared.isEmpty()) {

            return declared;
        }
        return INDEX_PREFIX + metadata.tableName() + '_' + String.join("_", columns);
    }
}
