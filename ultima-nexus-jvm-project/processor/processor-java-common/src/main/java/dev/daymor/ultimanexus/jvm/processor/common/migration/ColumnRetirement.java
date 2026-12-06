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
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

/**
 * Applies the column retirements an entity declares with {@code @GenerateMigration(retiredColumns = ...)}: a column
 * the entity no longer maps is dropped once, by a script of its own, and the lock records the drop together with the
 * condition that proves the column's data was migrated first.
 *
 * <p>
 * A retirement is accepted only when it cannot hide an accidental removal: the lock must record the column, the
 * entity must no longer map it, no recorded index, constraint or foreign key may still depend on it, and a
 * condition must say what was verified. A refused declaration records nothing, so the lock keeps describing what the
 * database holds. A dropped column cannot be mapped again under the same name.
 * </p>
 *
 * {@snippet :
 *
 * ColumnRetirement.Resolution resolution
 *     = new ColumnRetirement(lock).resolve("Playlist", "playlist", directive, shape, recordedClauses);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ColumnRetirement {

    /** Separates a column from its condition in a lock clause. */
    private static final String WHEN = " WHEN ";

    /** Follows the column in a diagnostic naming its table. */
    private static final String OF_TABLE = " of table ";

    /** Follows the declaration in a diagnostic about what the lock says. */
    private static final String BUT = ", but ";

    /** Opens a diagnostic naming the entity. */
    private static final String ENTITY = "Entity ";

    /** Follows the column in a diagnostic naming the declaration. */
    private static final String RETIRED_COLUMN = " retires the column ";

    /** The opening of the declaration, in the diagnostics about it. */
    private static final String DECLARATION = "@GenerateMigration(retiredColumns = @RetiredColumn(name = \"";

    /** The committed lock, updated as retirements are recorded. */
    private final MigrationLock lock;

    /**
     * Creates the retirement.
     *
     * @param committed the committed lock.
     */
    ColumnRetirement(final MigrationLock committed) {

        this.lock = committed;
    }

    /**
     * Validates the declared retirements of a table, records the new ones and works out the columns the table has
     * dropped.
     *
     * @param  entity   the entity's simple name.
     * @param  table    the table's name.
     * @param  declared the entity's migration directive.
     * @param  mapped   the table as the entity maps it now.
     * @param  recorded every clause the lock records for the table, its creation's and its alterations'.
     * @return          the retired columns' definitions, as the lock records them, and the refusals.
     */
    Resolution resolve(
        final String entity, final String table, final MigrationDirective declared, final TableShape mapped,
        final List<String> recorded) {

        final Map<String, Integer> already = retiredNames(table);
        final List<String> problems = new ArrayList<>(comeBack(entity, table, mapped, already));
        final Map<String, ColumnRetirementSpec> fresh = new LinkedHashMap<>();

        for (final ColumnRetirementSpec spec: declared.retiredColumns()) {

            final String column = bare(spec.name());

            if (!already.containsKey(column) && !fresh.containsKey(column)) {

                final Optional<String> problem = problemWith(entity, table, spec, mapped, recorded);
                problem.ifPresentOrElse(problems::add, () -> fresh.put(column, spec));
            }
        }

        if (problems.isEmpty() && !fresh.isEmpty()) {

            lock.record(MigrationLock.RETIRE_PREFIX + table,
                fresh.values().stream().map(spec -> spec.name() + WHEN + spec.unusedWhen()).toList());
        }
        final List<String> dropped = new ArrayList<>();
        retiredNames(table).keySet().forEach(column -> definitionIn(recorded, column).ifPresent(dropped::add));
        return new Resolution(dropped, problems);
    }

    /**
     * The retirements the lock records for a table, in version order.
     *
     * @param  table the table's name.
     * @return       each script's version and the columns it drops.
     */
    Map<Integer, List<ColumnRetirementSpec>> recorded(final String table) {

        final Map<Integer, List<ColumnRetirementSpec>> byVersion = new TreeMap<>();

        lock.scripts.forEach((version, script) -> {

            if (script.description().equals(MigrationLock.RETIRE_PREFIX + table)) {

                byVersion.put(version, script.held().stream().map(ColumnRetirement::specOf).toList());
            }
        });
        return Collections.unmodifiableMap(byVersion);
    }

    private static ColumnRetirementSpec specOf(final String held) {

        final int split = held.indexOf(WHEN);
        return new ColumnRetirementSpec(held.substring(0, split), held.substring(split + WHEN.length()));
    }

    private Map<String, Integer> retiredNames(final String table) {

        final Map<String, Integer> names = new LinkedHashMap<>();
        recorded(table).forEach((version, columns) -> columns.forEach(spec -> names.put(bare(spec.name()), version)));
        return names;
    }

    private List<String> comeBack(
        final String entity, final String table, final TableShape mapped, final Map<String, Integer> already) {

        return mapped.clauses()
            .stream()
            .map(clause -> bare(TableShape.columnNameOf(clause)))
            .filter(already::containsKey)
            .map(column -> ENTITY
                + entity
                + " maps the column "
                + column
                + OF_TABLE
                + table
                + " again, which "
                + lock.fileName()
                + " records as dropped by version "
                + MigrationWriter.padded(already.get(column))
                + ". A dropped column cannot come back under the same name: map the field to another column.")
            .toList();
    }

    private Optional<String> problemWith(
        final String entity, final String table, final ColumnRetirementSpec spec, final TableShape mapped,
        final List<String> recorded) {

        final String column = bare(spec.name());
        final String subject = ENTITY + entity + RETIRED_COLUMN + column + OF_TABLE + table;

        return incomplete(entity, spec, column).or(() -> unrecorded(subject, column, mapped, recorded))
            .or(() -> dependentOn(table, column, recorded).map(dependent -> subject
                + BUT
                + lock.fileName()
                + " records '"
                + dependent
                + "', which depends on it and was added by a script that would change once the column is gone. "
                + "Drop the column with a migration written by hand."));
    }

    private static
        Optional<String> incomplete(final String entity, final ColumnRetirementSpec spec, final String column) {

        final String head = DECLARATION + spec.name() + "\")) on " + entity;

        if (column.isEmpty() || spec.unusedWhen().isBlank()) {

            return Optional.of(head
                + " needs a column name and an unusedWhen condition: the condition is what the generated script "
                + "checks every row against before it drops the column, so a retirement always states what was "
                + "verified. Write TRUE for a column that holds nothing worth keeping.");
        }

        if (LockClauses.split(spec.unusedWhen()).stream().skip(1).findAny().isPresent()) {

            return Optional.of(head
                + " has an unusedWhen condition with a comma outside parentheses, which the lock cannot record "
                + "as one clause. Wrap the comma in parentheses or rewrite the condition.");
        }
        return Optional.empty();
    }

    private Optional<String> unrecorded(
        final String subject, final String column, final TableShape mapped, final List<String> recorded) {

        if (definitionIn(mapped.clauses(), column).isPresent()) {

            return Optional
                .of(subject + " but still maps it. Remove the field first, or take the column out of retiredColumns.");
        }

        if (definitionIn(recorded, column).isEmpty()) {

            return Optional.of(subject
                + BUT
                + lock.fileName()
                + " records no such column. Check the name against the lock: a column the lock does not know "
                + "was never created by a generated migration.");
        }
        return Optional.empty();
    }

    private static Optional<String> definitionIn(final List<String> clauses, final String column) {

        return clauses.stream().filter(clause -> column.equals(bare(TableShape.columnNameOf(clause)))).findFirst();
    }

    private Optional<String> dependentOn(final String table, final String column, final List<String> recorded) {

        final Pattern word
            = Pattern.compile("(?<![\\w])" + Pattern.quote(column) + "(?![\\w])", Pattern.CASE_INSENSITIVE);
        final Optional<String> clause = recorded.stream()
            .filter(candidate -> TableShape.columnNameOf(candidate) == null)
            .filter(candidate -> word.matcher(candidate).find())
            .findFirst();

        if (clause.isPresent()) {

            return clause;
        }
        return lock.scripts.values()
            .stream()
            .filter(script -> MigrationLock.FOREIGN_KEYS.equals(script.description()))
            .flatMap(script -> script.held().stream())
            .filter(held -> held.startsWith("fk_" + table + '_') || held.contains(" REFERENCES " + table + " ("))
            .filter(held -> word.matcher(held).find())
            .findFirst();
    }

    private static String bare(final @Nullable String identifier) {

        if (identifier == null) {

            return "";
        }
        return identifier.strip().replaceAll("^[\"`]|[\"`]$", "").toLowerCase(Locale.ROOT);
    }

    /**
     * What a table's retirements come to.
     *
     * @param  dropped  the definitions, as the lock records them, of the columns the table has dropped; the creation
     *                  and additions that created them keep rendering them.
     * @param  problems the declarations and mappings refused.
     * @author          Malcolm Rozé
     * @since           0.9.0
     */
    record Resolution(List<String> dropped, List<String> problems) {

        /**
         * Creates the resolution with immutable copies.
         *
         * @param dropped  the definitions of the dropped columns.
         * @param problems the refusals.
         */
        Resolution {

            dropped = List.copyOf(dropped);
            problems = List.copyOf(problems);
        }
    }
}
