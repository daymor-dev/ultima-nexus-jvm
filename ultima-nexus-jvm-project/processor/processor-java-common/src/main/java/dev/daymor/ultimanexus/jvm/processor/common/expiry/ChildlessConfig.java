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

package dev.daymor.ultimanexus.jvm.processor.common.expiry;

import java.util.List;
import java.util.Objects;

/**
 * The neutral reading of one {@code @PurgeChildless} declaration.
 *
 * <p>
 * Carries what the generator needs to emit the purge registration: the schedule name, the parent table and its
 * columns, the child tables that keep a parent alive and the declared limits and cadence, with no scheduler or
 * database type anywhere. The limits are those of an {@code @Expires} purge; their retention is the grace a parent
 * must outlive.
 * </p>
 *
 * {@snippet :
 *
 * ChildlessConfig config
 *     = ChildlessConfigReader.read(source, "SignInSession", "sign_in_session", plan, environment).orElseThrow();
 * }
 *
 * @param  name    the logical schedule name; never empty
 * @param  target  the parent table, its columns and its children
 * @param  limits  the grace and how much one run may delete
 * @param  cadence when the purge fires
 * @author         Malcolm Rozé
 * @see            ChildlessConfigReader
 * @since          0.9.0
 */
public record ChildlessConfig(String name, Target target, ExpiryConfig.Limits limits, ExpiryConfig.Cadence cadence) {

    /** The name of the table argument, in the null checks. */
    private static final String TABLE = "table";

    /**
     * Canonical constructor performing null-validation.
     *
     * @param name    the logical schedule name.
     * @param target  the parent table and its children.
     * @param limits  the grace and the bounds.
     * @param cadence when the purge fires.
     */
    public ChildlessConfig {

        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(limits, "limits");
        Objects.requireNonNull(cadence, "cadence");
    }

    /**
     * The parent table and the children that keep it alive, as the migration spells them.
     *
     * @param  table     the parent table, schema qualified when the entity names a schema
     * @param  idColumn  the parent's primary-key column
     * @param  ageColumn the column holding when the parent was written
     * @param  ageType   the name of the {@code ExpiryColumn} constant matching the age column's type
     * @param  children  the child tables; at least one
     * @author           Malcolm Rozé
     * @since            0.9.0
     */
    public record Target(String table, String idColumn, String ageColumn, String ageType, List<Child> children) {

        /**
         * Canonical constructor performing null-validation and copying the children.
         *
         * @param table     the parent table.
         * @param idColumn  the primary-key column.
         * @param ageColumn the age column.
         * @param ageType   the age column type constant.
         * @param children  the child tables.
         */
        public Target {

            Objects.requireNonNull(table, TABLE);
            Objects.requireNonNull(idColumn, "idColumn");
            Objects.requireNonNull(ageColumn, "ageColumn");
            Objects.requireNonNull(ageType, "ageType");
            children = List.copyOf(children);
        }
    }

    /**
     * A child table and the column in it that points at the parent.
     *
     * @param  table     the child table, schema qualified when the child names a schema
     * @param  keyColumn the child column holding the parent's key
     * @author           Malcolm Rozé
     * @since            0.9.0
     */
    public record Child(String table, String keyColumn) {

        /**
         * Canonical constructor performing null-validation.
         *
         * @param table     the child table.
         * @param keyColumn the child column.
         */
        public Child {

            Objects.requireNonNull(table, TABLE);
            Objects.requireNonNull(keyColumn, "keyColumn");
        }
    }
}
