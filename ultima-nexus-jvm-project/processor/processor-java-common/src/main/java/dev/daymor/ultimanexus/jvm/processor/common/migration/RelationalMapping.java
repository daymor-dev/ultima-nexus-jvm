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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.SchemaModel;

/**
 * What the persistence backend maps an entity's table to beyond the
 * columns its declared fields imply.
 *
 * <p>
 * The migration generator reads only the neutral entity model, yet the
 * physical table is decided by the backend that maps it: the columns it
 * injects (auditing, version, soft-delete), a composite key replacing the
 * single {@code id}, the column type it binds a field to (a JSON document,
 * a duration), and the separate tables it keeps a collection of simple
 * values in, and the database sequences its generated identifiers are drawn
 * from. The backend states those facts here, in vendor-free terms, so the
 * generated schema is the one that backend validates and writes to.
 * </p>
 *
 * {@snippet :
 *
 * RelationalMapping mapping = new RelationalMapping(List.of(new SpecialColumn("version", "bigint", false)), List.of(),
 *     Map.of("preferences", "jsonb"),
 *     List.of(new RelationalMapping.ValueCollection("aliases", "company_aliases", "company_id",
 *         new SpecialColumn("aliase", "varchar", false), "aliases_order", false)),
 *     List.of(new RelationalMapping.Sequence("company_seq", 50)));
 * }
 *
 * @param  specialColumns   the framework-injected columns appended to the
 *                          table.
 * @param  primaryKey       the composite primary-key columns, or empty for
 *                          the conventional single {@code id} key.
 * @param  columnTypes      the SQL type the backend binds a field's column
 *                          to, keyed by field name, overriding the type
 *                          derived from the Java type.
 * @param  valueCollections the collections of simple values the backend
 *                          keeps in a table of their own rather than in a
 *                          column of the entity's table.
 * @param  sequences        the database sequences the entity's generated
 *                          identifiers are drawn from, in declaration
 *                          order.
 * @author                  Malcolm Rozé
 * @since                   0.9.0
 */
public record RelationalMapping(
    List<SpecialColumn> specialColumns, List<SpecialColumn> primaryKey, Map<String, String> columnTypes,
    List<ValueCollection> valueCollections, List<Sequence> sequences) {

    /**
     * Defensively copies every component, keeping the column-type order
     * stable so the generated scripts are reproducible.
     */
    public RelationalMapping {

        specialColumns = List.copyOf(specialColumns);
        primaryKey = List.copyOf(primaryKey);
        columnTypes = Collections.unmodifiableMap(new LinkedHashMap<>(columnTypes));
        valueCollections = List.copyOf(valueCollections);
        sequences = List.copyOf(sequences);
    }

    /**
     * Creates a mapping that only adds framework-injected columns and,
     * optionally, a composite key — the shape of a backend that stores
     * every field in a column of the entity's own table and draws no
     * identifier from a sequence.
     *
     * {@snippet :
     *
     * RelationalMapping mapping = RelationalMapping.of(specialColumns, List.of());
     * }
     *
     * @param  specialColumns the framework-injected columns.
     * @param  primaryKey     the composite primary-key columns, or empty.
     * @return                the mapping.
     */
    public static RelationalMapping of(final List<SpecialColumn> specialColumns, final List<SpecialColumn> primaryKey) {

        return new RelationalMapping(specialColumns, primaryKey, Map.of(), List.of(), List.of());
    }

    /**
     * Returns the declared primary key as the columns of the entity's table,
     * typed the way every reference to the entity is typed.
     *
     * <p>
     * A strongly-typed or renamed key is a column the entity's id type alone
     * does not describe, so a model of the table — the migration's or the
     * schema documentation's — takes the key from here rather than from the
     * id type.
     * </p>
     *
     * {@snippet :
     *
     * List<SchemaModel.Column> key = mapping.keyColumns();
     * }
     *
     * @return the key columns, empty for the conventional single {@code id}
     *         column.
     */
    public List<SchemaModel.Column> keyColumns() {

        return primaryKey.stream()
            .map(key -> new SchemaModel.Column(key.name(), key.sqlType(), key.nullable(), true, false))
            .toList();
    }

    /**
     * Returns whether the field is stored in a table of its own rather than
     * in a column of the entity's table.
     *
     * @param  fieldName the entity field.
     * @return           whether a value collection holds the field.
     */
    public boolean isCollectionField(final String fieldName) {

        return valueCollections.stream().anyMatch(collection -> collection.fieldName().equals(fieldName));
    }

    /**
     * A collection of simple values the backend keeps in a table of its own,
     * one row per element, joined back to the owning row.
     *
     * {@snippet :
     *
     * RelationalMapping.ValueCollection aliases = new RelationalMapping.ValueCollection("aliases", "company_aliases",
     *     "company_id", new SpecialColumn("aliase", "varchar", false), "aliases_order", false);
     * }
     *
     * @param  fieldName   the entity field holding the collection.
     * @param  tableName   the collection table.
     * @param  ownerColumn the column referencing the owning row's key.
     * @param  value       the column holding one element.
     * @param  orderColumn the column holding an element's position, or empty
     *                     when the collection is unordered.
     * @param  distinct    whether an element occurs at most once per owner, so
     *                     the owner and the value together identify a row.
     * @author             Malcolm Rozé
     * @since              0.9.0
     */
    public record ValueCollection(
        String fieldName, String tableName, String ownerColumn, SpecialColumn value, String orderColumn,
        boolean distinct) {}

    /**
     * A database sequence the backend draws an entity's generated identifiers
     * from.
     *
     * <p>
     * The increment is part of the contract, not a tuning detail: a backend
     * that reserves a block of identifiers per database round trip expects
     * each call to advance the sequence by exactly that block size, and
     * refuses a sequence that advances by anything else.
     * </p>
     *
     * {@snippet :
     *
     * RelationalMapping.Sequence sequence = new RelationalMapping.Sequence("payment_seq", 50);
     * }
     *
     * @param  name      the sequence name.
     * @param  increment how far each call advances the sequence.
     * @author           Malcolm Rozé
     * @since            0.9.0
     */
    public record Sequence(String name, long increment) {}
}
