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

import dev.daymor.ultimanexus.jvm.application.contract.filter.RelationshipFilters;

/**
 * Renders the statement that turns the identifiers of related rows into the identifiers of the owners reaching them,
 * for the relational backends that run SQL with named parameters.
 *
 * <p>
 * Table and column names are the literals the generator wrote from the mapping, quoted through
 * {@link SqlIdentifiers}; the related identifiers and the row bound are named parameters, never concatenated. The
 * statement selects distinct owners and stops at the bound it is given, so a relationship reaching more owners than
 * {@link RelationshipFilters#MAX_ROWS} costs one row more than the bound, not the whole table.
 * </p>
 *
 * {@snippet :
 *
 * String sql = RelationshipSql.ownerIds(relationship);
 *
 * jdbc.queryForList(sql, Map.of(RelationshipSql.IDS_PARAM, relatedIds, RelationshipSql.LIMIT_PARAM, limit),
 *     Object.class);
 * }
 *
 * @author Malcolm Rozé
 * @see    RelationshipFilters
 * @since  0.9.0
 */
public final class RelationshipSql {

    /** The named parameter holding the related rows' identifiers. */
    public static final String IDS_PARAM = "ids";

    /** The named parameter holding the most owners to return. */
    public static final String LIMIT_PARAM = "limit";

    /** The identifier column every table carries. */
    private static final String ID_COLUMN = "id";

    private RelationshipSql() {

        // Not instantiable
    }

    /**
     * Returns the statement selecting the owners that reach any of the related rows.
     *
     * @param  relationship the registered relationship, never a to-one.
     * @return              the statement, taking {@link #IDS_PARAM} and {@link #LIMIT_PARAM}.
     */
    public static String ownerIds(final RelationshipFilters.Relationship relationship) {

        final String owner = SqlIdentifiers.quoted(relationship.ownerColumn());

        return switch (relationship.kind()) {

            case JOIN_TABLE -> select(owner, relationship.table(), relationship.targetColumn(), "");
            case INVERSE_KEY -> select(owner, relationship.table(), ID_COLUMN, " AND " + owner + " IS NOT NULL");
            case TO_ONE -> throw new IllegalArgumentException(
                "A to-one relationship '" + relationship.name() + "' is answered by the owner's own foreign key");
        };
    }

    private static String select(final String owner, final String table, final String matched, final String extra) {

        return "SELECT DISTINCT "
            + owner
            + " FROM "
            + SqlIdentifiers.quoted(table)
            + " WHERE "
            + SqlIdentifiers.quoted(matched)
            + " IN (:"
            + IDS_PARAM
            + ')'
            + extra
            + " LIMIT :"
            + LIMIT_PARAM;
    }
}
