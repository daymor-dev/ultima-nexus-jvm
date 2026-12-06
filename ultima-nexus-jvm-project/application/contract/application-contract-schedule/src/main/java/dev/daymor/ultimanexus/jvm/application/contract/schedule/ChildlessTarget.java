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

package dev.daymor.ultimanexus.jvm.application.contract.schedule;

import java.util.List;
import java.util.Objects;

/**
 * The parent table of a childless purge and the child tables that keep a parent alive.
 *
 * <p>
 * A parent is purged when no child table holds a row pointing at it and it is older than the policy's retention,
 * which is the grace that keeps a parent just written, whose first child is still on its way, from being taken.
 * The parent is addressed by alias in the statements so a child table may be the parent's own.
 * </p>
 *
 * {@snippet :
 *
 * ChildlessTarget target = new ChildlessTarget("sign-in-session-childless", "sign_in_session", "id", "created_at",
 *     ExpiryColumn.INSTANT, List.of(new ChildlessTarget.Child("refresh_token", "session_id")));
 * }
 *
 * @param  name      the purge's schedule name
 * @param  table     the parent table, optionally schema qualified
 * @param  idColumn  the parent's primary-key column
 * @param  ageColumn the column holding when the parent was written
 * @param  ageType   the temporal type of the age column
 * @param  children  the child tables, each with the column pointing at the parent; at least one
 * @author           Malcolm Rozé
 * @see              PurgeTarget
 * @since            0.9.0
 */
public record ChildlessTarget(
    String name, String table, String idColumn, String ageColumn, ExpiryColumn ageType, List<Child> children)
    implements PurgeTarget {

    /** The role of the table, in the diagnostics and the null checks. */
    private static final String TABLE = "table";

    /** The alias of the parent in the statements. */
    private static final String PARENT = "p";

    /**
     * Canonical constructor validating the names and copying the children.
     *
     * @param  name                     the purge's schedule name
     * @param  table                    the parent table
     * @param  idColumn                 the parent's primary-key column
     * @param  ageColumn                the column holding when the parent was written
     * @param  ageType                  the temporal type of the age column
     * @param  children                 the child tables
     * @throws IllegalArgumentException when the name is blank, no child is given or an identifier is malformed
     */
    public ChildlessTarget {

        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(table, TABLE);
        Objects.requireNonNull(idColumn, "idColumn");
        Objects.requireNonNull(ageColumn, "ageColumn");
        Objects.requireNonNull(ageType, "ageType");
        children = List.copyOf(children);

        if (name.isBlank()) {

            throw new IllegalArgumentException("The name of a childless target must not be blank.");
        }

        if (children.isEmpty()) {

            throw new IllegalArgumentException("A childless target needs at least one child table.");
        }
        Identifiers.requireTable(TABLE, table);
        Identifiers.requireColumn("id column", idColumn);
        Identifiers.requireColumn("age column", ageColumn);
    }

    @Override
    public List<PurgeStep> steps() {

        final String tableRef = table + ' ' + PARENT;
        final String id = PARENT + '.' + idColumn;
        final String age = PARENT + '.' + ageColumn;
        final StringBuilder predicate = new StringBuilder(ExpiryStatements.before(age));

        for (int index = 0; index < children.size(); index++) {

            predicate.append(" AND NOT EXISTS (SELECT 1 FROM ")
                .append(children.get(index).table())
                .append(" c")
                .append(index)
                .append(" WHERE c")
                .append(index)
                .append('.')
                .append(children.get(index).keyColumn())
                .append(" = ")
                .append(id)
                .append(')');
        }
        final String test = predicate.toString();

        return List.of(new PurgeStep(PurgeStep.Kind.CHILDLESS, ExpiryStatements.selectWhere(tableRef, id, test, age),
            ExpiryStatements.deleteWhere(tableRef, id, test), ageType));
    }

    /**
     * A child table and the column in it that points at the parent.
     *
     * @param  table     the child table, optionally schema qualified
     * @param  keyColumn the child column holding the parent's key
     * @author           Malcolm Rozé
     * @since            0.9.0
     */
    public record Child(String table, String keyColumn) {

        /**
         * Canonical constructor validating the names.
         *
         * @param table     the child table.
         * @param keyColumn the child column pointing at the parent.
         */
        public Child {

            Objects.requireNonNull(table, TABLE);
            Objects.requireNonNull(keyColumn, "keyColumn");
            Identifiers.requireTable("child table", table);
            Identifiers.requireColumn("child key column", keyColumn);
        }
    }
}
