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
 * The statements that rewrite one side's membership of a many-to-many join table, shared by the blocking JDBC and the
 * reactive R2DBC backends.
 *
 * <p>
 * A join table belongs to neither aggregate, so nothing in the store writes it when an owner is saved: the generated
 * adapter does, replacing the owner's whole membership with the collection the caller supplied (delete, then one insert
 * per member). The names come from the entity mapping at generation time, never from a request, and are quoted; every
 * value is a named parameter. The insert carries {@code ON CONFLICT DO NOTHING}, so a repeated member of the supplied
 * collection is one link rather than a primary-key violation.
 * </p>
 *
 * {@snippet :
 *
 * RelationalLinks links = new RelationalLinks("track_tag", "track_id", "tag_id");
 *
 * links.deleteSql(); // DELETE FROM "track_tag" WHERE "track_id" = :ownerId
 * }
 *
 * @param  table        the join table.
 * @param  ownerColumn  the join table's column referencing the owning row.
 * @param  targetColumn the join table's column referencing the related row.
 * @author              Malcolm Rozé
 * @see                 ChildLinks
 * @since               0.9.0
 */
public record RelationalLinks(String table, String ownerColumn, String targetColumn) {

    /** The named parameter holding the owning row's id. */
    public static final String OWNER_PARAM = "ownerId";

    /** The named parameter holding one related row's id. */
    public static final String TARGET_PARAM = "targetId";

    /**
     * Creates the description of one join table.
     *
     * @param table        the join table.
     * @param ownerColumn  the join table's column referencing the owning row.
     * @param targetColumn the join table's column referencing the related row.
     */
    public RelationalLinks {

        Objects.requireNonNull(table, "table");
        Objects.requireNonNull(ownerColumn, "ownerColumn");
        Objects.requireNonNull(targetColumn, "targetColumn");
    }

    /**
     * The statement removing every link of the owning row.
     *
     * @return the SQL, binding {@value #OWNER_PARAM}.
     */
    public String deleteSql() {

        return "DELETE FROM "
            + SqlIdentifiers.quoted(table)
            + " WHERE "
            + SqlIdentifiers.quoted(ownerColumn)
            + " = :"
            + OWNER_PARAM;
    }

    /**
     * The statement adding one link, idempotently.
     *
     * @return the SQL, binding {@value #OWNER_PARAM} and {@value #TARGET_PARAM}.
     */
    public String insertSql() {

        return "INSERT INTO "
            + SqlIdentifiers.quoted(table)
            + " ("
            + SqlIdentifiers.quoted(ownerColumn)
            + ", "
            + SqlIdentifiers.quoted(targetColumn)
            + ") VALUES (:"
            + OWNER_PARAM
            + ", :"
            + TARGET_PARAM
            + ") ON CONFLICT DO NOTHING";
    }
}
