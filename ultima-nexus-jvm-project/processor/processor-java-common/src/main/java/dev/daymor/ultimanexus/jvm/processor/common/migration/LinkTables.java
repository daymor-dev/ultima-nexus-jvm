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

import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.SchemaModel;
import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.TargetTables;

/**
 * Builds the tables that hold rows belonging to another entity's row: a
 * many-to-many join table and a collection-of-values table.
 *
 * <p>
 * Every row of such a table exists only for the rows it references, so each
 * reference is a foreign key that cascades on delete: removing a company
 * removes its label links and its aliases, instead of leaving rows that point
 * at nothing or blocking the delete. The references are resolved when the
 * migration is written, once every entity of the compilation is known, so a
 * target entity with its own table name — or one stored in its hierarchy
 * root's table — is referenced where its rows actually live. A target the
 * compilation does not define gets no constraint, since the migration cannot
 * know that its table exists.
 * </p>
 *
 * <p>
 * The constraints are added by the script that runs after every table is
 * created, so the order the tables are created in does not matter. The
 * foreign keys constrain nothing the link surfaces rely on: a repeated link
 * still ends in {@code ON CONFLICT DO NOTHING} on the primary key, while a
 * link to a row that does not exist is refused by the database rather than
 * stored.
 * </p>
 *
 * {@snippet :
 *
 * SchemaModel companyLabel = LinkTables.joinTable(
 *     new LinkTables.JoinTable("CompanyLabelJoinTable", "company_label", "Company", "company_id", "Label", "label_id"),
 *     targets);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class LinkTables {

    /** The SQL type a reference to an entity of unknown key type is given. */
    private static final String DEFAULT_KEY_TYPE = "uuid";

    /** The SQL type of a collection element's position. */
    private static final String ORDER_TYPE = "integer";

    /** The prefix of an index name. */
    private static final String INDEX_PREFIX = "idx_";

    /** The entity-name suffix distinguishing a collection-of-values table model. */
    private static final String COLLECTION_ENTITY_SUFFIX = "Collection";

    private LinkTables() {

        // Not instantiable
    }

    /**
     * Builds a many-to-many join table, keyed by both references.
     *
     * @param  link    the join table's shape.
     * @param  targets the table and key type of every entity of the
     *                 compilation.
     * @return         the join table.
     */
    static SchemaModel joinTable(final JoinTable link, final TargetTables targets) {

        final String ownerKey = keyTypeOf(link.ownerEntity(), DEFAULT_KEY_TYPE, targets);
        final List<SchemaModel.Column> columns
            = List.of(new SchemaModel.Column(link.ownerColumn(), ownerKey, false, true, true), new SchemaModel.Column(
                link.targetColumn(), keyTypeOf(link.targetEntity(), ownerKey, targets), false, true, true));
        final List<SchemaModel.ForeignKey> keys = new ArrayList<>(2);
        addReference(keys, link.ownerColumn(), link.ownerEntity(), targets);
        addReference(keys, link.targetColumn(), link.targetEntity(), targets);

        // The primary key leads with the owner column, so it already serves lookups by owner;
        // reads from the other side need an index of their own.
        return new SchemaModel(link.entityName(), link.tableName(), columns, List.of(), List.of(), keys,
            List.of(SchemaModel.Index.of(INDEX_PREFIX + link.tableName() + '_' + link.targetColumn(),
                List.of(link.targetColumn()))));
    }

    /**
     * Builds the table holding one row per element of a collection of simple
     * values, keyed the way the persistence provider keys it: by position for
     * an ordered collection, by value for a distinct one, and not at all for
     * a bag, which may hold the same element twice.
     *
     * @param  collection  the collection's shape.
     * @param  ownerEntity the simple name of the entity owning the collection.
     * @param  targets     the table and key type of every entity of the
     *                     compilation.
     * @return             the collection table.
     */
    static SchemaModel valueCollection(
        final RelationalMapping.ValueCollection collection, final String ownerEntity, final TargetTables targets) {

        final boolean ordered = !collection.orderColumn().isEmpty();
        final List<SchemaModel.Column> columns = new ArrayList<>(3);
        columns.add(new SchemaModel.Column(collection.ownerColumn(), keyTypeOf(ownerEntity, DEFAULT_KEY_TYPE, targets),
            false, ordered || collection.distinct(), true));
        columns.add(new SchemaModel.Column(collection.value().name(), collection.value().sqlType(),
            collection.value().nullable(), !ordered && collection.distinct(), false));

        if (ordered) {

            columns.add(new SchemaModel.Column(collection.orderColumn(), ORDER_TYPE, false, true, false));
        }
        final List<SchemaModel.ForeignKey> keys = new ArrayList<>(1);
        addReference(keys, collection.ownerColumn(), ownerEntity, targets);
        final List<SchemaModel.Index> indexes;

        if (ordered || collection.distinct()) {

            indexes = List.of();
        } else {

            indexes
                = List.of(SchemaModel.Index.of(INDEX_PREFIX + collection.tableName() + '_' + collection.ownerColumn(),
                    List.of(collection.ownerColumn())));
        }
        return new SchemaModel(collectionEntityName(ownerEntity, collection), collection.tableName(), columns,
            List.of(), List.of(), keys, indexes);
    }

    /**
     * Returns the name a collection table's migration entry is keyed by.
     *
     * @param  ownerEntity the simple name of the entity owning the collection.
     * @param  collection  the collection.
     * @return             the entry name.
     */
    static String collectionEntityName(final String ownerEntity, final RelationalMapping.ValueCollection collection) {

        return ownerEntity + NamingConventions.capitalize(collection.fieldName()) + COLLECTION_ENTITY_SUFFIX;
    }

    private static void addReference(
        final List<SchemaModel.ForeignKey> keys, final String column, final String entity, final TargetTables targets) {

        final String table = targets.tableNameOf(entity);

        if (table != null) {

            keys.add(
                new SchemaModel.ForeignKey(column, table, targets.keyColumnOf(entity), SchemaModel.OnDelete.CASCADE));
        }
    }

    private static String keyTypeOf(final String entity, final String fallback, final TargetTables targets) {

        final String keyType = targets.idSqlTypeOf(entity);

        if (keyType == null) {

            return fallback;
        }
        return keyType;
    }

    /**
     * The shape of a many-to-many join table, named after the entities it
     * links.
     *
     * @param  entityName   the name the table's migration entry is keyed by.
     * @param  tableName    the join table.
     * @param  ownerEntity  the simple name of the owning entity.
     * @param  ownerColumn  the column referencing the owning row.
     * @param  targetEntity the simple name of the linked entity.
     * @param  targetColumn the column referencing the linked row.
     * @author              Malcolm Rozé
     * @since               0.9.0
     */
    record JoinTable(
        String entityName, String tableName, String ownerEntity, String ownerColumn, String targetEntity,
        String targetColumn) {}
}
