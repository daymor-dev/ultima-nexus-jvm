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

package dev.daymor.ultimanexus.jvm.infrastructure.relational;

import java.util.Objects;

/**
 * The statements that re-parent the children of a one-to-many collection stored by the child's foreign-key column,
 * shared by the blocking JDBC and the reactive R2DBC backends.
 *
 * <p>
 * The collection a caller supplies is the owner's whole set of children: the children pointing at the owner that are
 * not in it are detached (their foreign key set to {@code NULL}, which a {@code NOT NULL} column refuses, so the write
 * fails and nothing is stored), and the ones in it are attached. Names come from the entity mapping at generation
 * time and are quoted; every value is a named parameter.
 * </p>
 *
 * {@snippet :
 *
 * ChildLinks children = new ChildLinks("track", "id", "album_id");
 *
 * children.attachSql(); // UPDATE "track" SET "album_id" = :ownerId WHERE "id" IN (:targetIds)
 * }
 *
 * @param  table            the child table.
 * @param  idColumn         the child table's identifier column.
 * @param  foreignKeyColumn the child table's column referencing the owning row.
 * @author                  Malcolm Rozé
 * @see                     RelationalLinks
 * @since                   0.9.0
 */
public record ChildLinks(String table, String idColumn, String foreignKeyColumn) {

    /** The named parameter holding the owning row's id. */
    public static final String OWNER_PARAM = "ownerId";

    /** The named parameter holding the children's ids. */
    public static final String TARGETS_PARAM = "targetIds";

    /** The opening of an update statement. */
    private static final String UPDATE = "UPDATE ";

    /** The assignment clause of an update statement. */
    private static final String SET = " SET ";

    /** The comparison of a column with a bound parameter. */
    private static final String EQUALS_PARAM = " = :";

    /**
     * Creates the description of one child table.
     *
     * @param table            the child table.
     * @param idColumn         the child table's identifier column.
     * @param foreignKeyColumn the child table's column referencing the owning row.
     */
    public ChildLinks {

        Objects.requireNonNull(table, "table");
        Objects.requireNonNull(idColumn, "idColumn");
        Objects.requireNonNull(foreignKeyColumn, "foreignKeyColumn");
    }

    /**
     * The statement detaching every child of the owner.
     *
     * @return the SQL, binding {@value #OWNER_PARAM}.
     */
    public String detachAllSql() {

        return UPDATE
            + SqlIdentifiers.quoted(table)
            + SET
            + SqlIdentifiers.quoted(foreignKeyColumn)
            + " = NULL WHERE "
            + SqlIdentifiers.quoted(foreignKeyColumn)
            + EQUALS_PARAM
            + OWNER_PARAM;
    }

    /**
     * The statement detaching the owner's children that are not among the kept ones.
     *
     * @return the SQL, binding {@value #OWNER_PARAM} and {@value #TARGETS_PARAM}.
     */
    public String detachOthersSql() {

        return detachAllSql() + " AND " + SqlIdentifiers.quoted(idColumn) + " NOT IN (:" + TARGETS_PARAM + ')';
    }

    /**
     * The statement attaching the given children to the owner.
     *
     * @return the SQL, binding {@value #OWNER_PARAM} and {@value #TARGETS_PARAM}.
     */
    public String attachSql() {

        return UPDATE
            + SqlIdentifiers.quoted(table)
            + SET
            + SqlIdentifiers.quoted(foreignKeyColumn)
            + EQUALS_PARAM
            + OWNER_PARAM
            + " WHERE "
            + SqlIdentifiers.quoted(idColumn)
            + " IN (:"
            + TARGETS_PARAM
            + ')';
    }
}
