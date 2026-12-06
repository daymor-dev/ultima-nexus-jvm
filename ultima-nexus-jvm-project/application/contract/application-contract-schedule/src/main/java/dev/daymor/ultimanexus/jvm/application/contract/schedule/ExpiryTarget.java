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

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * The table and columns an expiry purge works on.
 *
 * <p>
 * The names come from the entity mapping at build time and are spliced into the purge statements, which a bind
 * parameter cannot carry. They are therefore checked against a strict identifier grammar, so a name that is not a
 * plain, optionally quoted and schema-qualified identifier is refused before it can reach a statement.
 * </p>
 *
 * <p>
 * A target with a {@link SpentColumn} also purges the rows marked spent before they expired, as a second rule that
 * runs after the expired one.
 * </p>
 *
 * {@snippet :
 *
 * ExpiryTarget target
 *     = new ExpiryTarget("login-attempt-expiry", "login_attempt", "id", "attempted_at", ExpiryColumn.INSTANT);
 * }
 *
 * @param  name         the purge's schedule name
 * @param  table        the table rows are deleted from, optionally schema qualified
 * @param  idColumn     the primary-key column
 * @param  expiryColumn the column holding the moment a row expires
 * @param  expiryType   the temporal type of the expiry column
 * @param  spent        the column marking a row spent before it expires, or {@code null}
 * @author              Malcolm Rozé
 * @see                 ExpiryStatements
 * @since               0.9.0
 */
public record ExpiryTarget(
    String name, String table, String idColumn, String expiryColumn, ExpiryColumn expiryType,
    @Nullable SpentColumn spent) implements PurgeTarget {

    /** The role of the table, in the diagnostics and the null checks. */
    private static final String TABLE = "table";

    /**
     * Canonical constructor validating the names.
     *
     * @param  name                     the purge's schedule name
     * @param  table                    the table rows are deleted from
     * @param  idColumn                 the primary-key column
     * @param  expiryColumn             the column holding the moment a row expires
     * @param  expiryType               the temporal type of the expiry column
     * @param  spent                    the column marking a row spent, or {@code null}
     * @throws IllegalArgumentException when the name is blank or an identifier is malformed
     */
    public ExpiryTarget {

        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(table, TABLE);
        Objects.requireNonNull(idColumn, "idColumn");
        Objects.requireNonNull(expiryColumn, "expiryColumn");
        Objects.requireNonNull(expiryType, "expiryType");

        if (name.isBlank()) {

            throw new IllegalArgumentException("The name of an expiry target must not be blank.");
        }
        Identifiers.requireTable(TABLE, table);
        Identifiers.requireColumn("id column", idColumn);
        Identifiers.requireColumn("expiry column", expiryColumn);
    }

    /**
     * Creates a target that purges expired rows only.
     *
     * @param name         the purge's schedule name
     * @param table        the table rows are deleted from
     * @param idColumn     the primary-key column
     * @param expiryColumn the column holding the moment a row expires
     * @param expiryType   the temporal type of the expiry column
     */
    public ExpiryTarget(
        final String name, final String table, final String idColumn, final String expiryColumn,
        final ExpiryColumn expiryType) {

        this(name, table, idColumn, expiryColumn, expiryType, null);
    }

    @Override
    public List<PurgeStep> steps() {

        final List<PurgeStep> steps = new ArrayList<>(2);
        final String expired = ExpiryStatements.before(expiryColumn);

        steps.add(
            new PurgeStep(PurgeStep.Kind.EXPIRED, ExpiryStatements.selectWhere(table, idColumn, expired, expiryColumn),
                ExpiryStatements.deleteWhere(table, idColumn, expired), expiryType));

        if (spent != null) {

            steps.add(spentStep(spent));
        }
        return List.copyOf(steps);
    }

    private PurgeStep spentStep(final SpentColumn column) {

        final ExpiryColumn type = column.momentType();

        if (type == null) {

            final String flagged = column.column() + " = TRUE";

            return new PurgeStep(PurgeStep.Kind.SPENT, ExpiryStatements.selectWhere(table, idColumn, flagged, idColumn),
                ExpiryStatements.deleteWhere(table, idColumn, flagged), null);
        }
        final String consumed = ExpiryStatements.before(column.column());

        return new PurgeStep(PurgeStep.Kind.SPENT,
            ExpiryStatements.selectWhere(table, idColumn, consumed, column.column()),
            ExpiryStatements.deleteWhere(table, idColumn, consumed), type);
    }
}
