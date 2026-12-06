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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares that a column the entity no longer maps is to be dropped from its table, once, by a generated migration.
 *
 * <p>
 * Removing a field never drops its column: a generated migration only adds to a table a database may already hold, so
 * the build refuses an entity that stops mapping a recorded column. A column is retired on purpose, in two steps
 * (expand, then contract): first stop reading and writing it and move whatever it held elsewhere, in a release of its
 * own; then remove the field and list the column here, in the release that no longer needs it.
 * </p>
 *
 * <p>
 * The generated script refuses to run while a row still holds data the column is declared to have lost:
 * {@link #unusedWhen()} is the SQL condition every remaining row satisfies once the data was migrated, and the drop
 * fails, naming the column, when a row does not. The condition is required, so that a retirement states what was
 * verified; a column that holds nothing worth keeping says so with {@code "TRUE"}.
 * </p>
 *
 * {@snippet :
 * // Playlist.shared (boolean) was replaced by invitations; every row had it cleared first.
 * @GenerateMigration(retiredColumns = @RetiredColumn(name = "shared", unusedWhen = "shared = false"))
 * public record Playlist(@Nullable UUID id, String name) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    GenerateMigration#retiredColumns()
 * @since  0.9.0
 */
@Target({})
@Retention(RetentionPolicy.CLASS)
public @interface RetiredColumn {

    /**
     * The column to drop, as the database names it (for example {@code "shared"} or {@code "last_seen_at"}).
     *
     * @return the column name.
     */
    String name();

    /**
     * The SQL condition every row satisfies once the column's data was migrated away, evaluated against the table's
     * rows (for example {@code "shared = false"} or {@code "legacy_code IS NULL"}). The drop is refused, and the
     * deployment with it, while any row fails the condition. Use {@code "TRUE"} for a column that holds nothing
     * worth keeping.
     *
     * @return the condition.
     */
    String unusedWhen();
}
