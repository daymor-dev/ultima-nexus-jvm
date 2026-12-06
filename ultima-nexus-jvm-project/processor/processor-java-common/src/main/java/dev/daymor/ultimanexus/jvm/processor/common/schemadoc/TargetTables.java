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

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

/**
 * What one entity needs to know about the entities it points at.
 *
 * <p>
 * A foreign-key column needs two facts about its target that the referencing
 * entity does not carry: the SQL type of the target's primary key, so the column
 * can be declared at all, and the target's table name, so the constraint can name
 * what it references. Both are only knowable once every entity has been seen,
 * which is why they arrive as a lookup rather than as metadata on the property.
 * </p>
 *
 * {@snippet :
 *
 * TargetTables targets = TargetTables.of(everyEntityMetadata);
 *
 * SchemaModel model = SchemaModelFactory.from(metadata, targets);
 * }
 *
 * @param  byEntityName the target facts, keyed by entity simple name.
 * @author              Malcolm Rozé
 * @see                 SchemaModelFactory
 * @since               0.9.0
 */
public record TargetTables(Map<String, Target> byEntityName) {

    /** The lookup of a round in which no other entity was seen. */
    private static final TargetTables EMPTY = new TargetTables(Map.of());

    /**
     * Canonical constructor taking an order-preserving, unmodifiable copy.
     *
     * @param byEntityName the target facts.
     */
    public TargetTables {

        byEntityName = Collections.unmodifiableMap(new LinkedHashMap<>(byEntityName));
    }

    /**
     * The lookup for a round in which no other entity is known.
     *
     * @return the empty lookup.
     */
    public static TargetTables empty() {

        return EMPTY;
    }

    /**
     * Builds the lookup from every entity the round saw.
     *
     * <p>
     * Here rather than at the caller because the two facts it needs — the
     * primary-key type and the table name — are both derived from an entity, and
     * deriving them beside the record that holds them keeps the one rule in one
     * place.
     * </p>
     *
     * @param  entities every entity in the round.
     * @return          the lookup.
     */
    public static TargetTables of(final Collection<EntityMetadata> entities) {

        final Map<String, Target> index = new LinkedHashMap<>(entities.size());

        entities.forEach(metadata -> index.put(metadata.entitySimpleName(), targetOf(metadata)));

        return new TargetTables(index);
    }

    private static Target targetOf(final EntityMetadata metadata) {

        return new Target(SchemaModelFactory.idSqlType(metadata), metadata.tableName());
    }

    /**
     * The SQL type of the target's primary key.
     *
     * @param  entityName the target entity's simple name.
     * @return            the SQL type, or {@code null} for an unknown target.
     */
    public @Nullable String idSqlTypeOf(final String entityName) {

        final Target target = byEntityName.get(entityName);

        if (target == null) {

            return null;
        }
        return target.idSqlType();
    }

    /**
     * The target's table name.
     *
     * @param  entityName the target entity's simple name.
     * @return            the table name, or {@code null} for an unknown target.
     */
    public @Nullable String tableNameOf(final String entityName) {

        final Target target = byEntityName.get(entityName);

        if (target == null) {

            return null;
        }
        return target.tableName();
    }

    /**
     * The column a reference to the target joins on.
     *
     * @param  entityName the target entity's simple name.
     * @return            its primary-key column, {@code id} unless the target
     *                    renames it or the target is unknown.
     */
    public String keyColumnOf(final String entityName) {

        final Target target = byEntityName.get(entityName);

        if (target == null) {

            return Target.DEFAULT_KEY_COLUMN;
        }
        return target.keyColumn();
    }

    /**
     * One target entity's relevant facts.
     *
     * @param  idSqlType the SQL type of its primary key.
     * @param  tableName its table name.
     * @param  keyColumn its primary-key column, which a reference joins on.
     * @author           Malcolm Rozé
     * @since            0.9.0
     */
    public record Target(String idSqlType, String tableName, String keyColumn) {

        /** The conventional primary-key column. */
        public static final String DEFAULT_KEY_COLUMN = "id";

        /**
         * Creates the facts of a target keyed by the conventional {@code id}
         * column.
         *
         * @param idSqlType the SQL type of its primary key.
         * @param tableName its table name.
         */
        public Target(final String idSqlType, final String tableName) {

            this(idSqlType, tableName, DEFAULT_KEY_COLUMN);
        }
    }
}
