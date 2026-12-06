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

package dev.daymor.ultimanexus.jvm.infrastructure.jooq;

import java.util.ArrayList;
import java.util.List;

import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.Table;
import org.jooq.impl.DSL;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;

/**
 * Translates a framework-agnostic {@link FilterRequest} into a jOOQ
 * {@link Condition} against a generated table.
 *
 * <p>
 * This is the read-side boundary where the framework's neutral filter
 * model — a list of {@link FilterCriterion} combined with AND or OR —
 * meets jOOQ's type-safe condition DSL. Each criterion's
 * {@link Operator} maps to the equivalent jOOQ comparison; the column is
 * resolved by snake-case name through {@link Table#field(String)}, which
 * matches the column names the generated migration (and therefore the
 * generated tables) carry. Because the translation never mentions a JPA
 * entity, it proves the framework's query surface is not ORM-shaped.
 * </p>
 *
 * <p>
 * The scalar comparison operators — equality, ordering, range,
 * set-membership, string matching (with case-insensitive and negated
 * variants), and null tests — are supported. Collection-cardinality and
 * regular-expression operators (for example {@code SIZE_EQ},
 * {@code MEMBER_OF}) are not meaningful against a flat relational column
 * and are rejected with a clear message. {@code MATCHES} is supported: it
 * becomes the PostgreSQL {@code tsvector @@ tsquery} match against the
 * generated full-text column.
 * </p>
 *
 * {@snippet :
 * Condition condition = JooqConditionFactory.toCondition(ACCOUNT,
 *     FilterRequest.of(FilterCriterion.of("reference", Operator.EQ, "REF-1")));
 *
 * dsl.selectFrom(ACCOUNT).where(condition).fetch();
 * }
 *
 * @author Malcolm Rozé
 * @see    JooqQueryExecutor
 * @since  0.9.0
 */
public final class JooqConditionFactory {

    /** The segment naming a relationship's identifier in a filter path. */
    private static final String ID_SEGMENT = "id";

    /** The suffix the generated schema gives a to-one relationship's foreign-key column. */
    private static final String FOREIGN_KEY_SUFFIX = "_id";

    private JooqConditionFactory() {

        // Not instantiable
    }

    /**
     * Translates the filter request into a single jOOQ condition,
     * combining the criteria with OR when
     * {@link FilterRequest#combineWithOr()} is set and AND otherwise. An
     * empty request yields {@link DSL#noCondition()}, which matches every
     * row.
     *
     * @param  table  the generated table the columns belong to.
     * @param  filter the framework filter request.
     * @return        the equivalent jOOQ condition.
     */
    public static Condition toCondition(final Table<?> table, final FilterRequest filter) {

        if (filter.criteria().isEmpty()) {

            return DSL.noCondition();
        }
        final List<Condition> conditions = new ArrayList<>(filter.criteria().size());

        for (final FilterCriterion criterion: filter.criteria()) {

            conditions.add(toCondition(table, criterion));
        }

        if (filter.combineWithOr()) {

            return DSL.or(conditions);
        }
        return DSL.and(conditions);
    }

    private static Condition toCondition(final Table<?> table, final FilterCriterion criterion) {

        final List<@Nullable Object> values = criterion.values();

        if (criterion.operator() == Operator.MATCHES) {

            return fullTextMatch(table, criterion.field(), JooqOperatorTranslator.text(values, 0));
        }
        final Field<Object> field = field(table, criterion.field());

        return JooqOperatorTranslator.translate(field, criterion.operator(), values);
    }

    /**
     * Returns the full-text term the request filters on, or {@code null}
     * when it names none.
     *
     * <p>
     * The relevance sort ranks against the same term the filter matched
     * on, and only the request knows it, so the read side reads it back
     * out here rather than the caller passing it twice.
     * </p>
     *
     * @param  filter the framework filter request.
     * @return        the search term, or {@code null}.
     */
    public static @Nullable String fullTextTerm(final FilterRequest filter) {

        for (final FilterCriterion criterion: filter.criteria()) {

            if (criterion.operator() == Operator.MATCHES && !criterion.values().isEmpty()) {

                return JooqOperatorTranslator.text(criterion.values(), 0);
            }
        }
        return null;
    }

    /**
     * Builds the PostgreSQL full-text match a {@code MATCHES} criterion
     * asks for.
     *
     * <p>
     * The generated {@code search_vector} column holds the document, so
     * the match is the standard {@code tsvector @@ tsquery}. The column
     * is named rather than taken from the generated table: it is a stored
     * generated column of a PostgreSQL-only type, which the code
     * generator's SQL parser cannot read and therefore emits no field
     * for. The match is a plain-SQL template because no jOOQ DSL operator
     * models it; the term stays a bind value, so a search phrase is never
     * concatenated into SQL.
     * </p>
     *
     * @param  table the table being filtered.
     * @param  name  the full-text property name.
     * @param  term  the user-supplied search term.
     * @return       the match condition.
     */
    private static Condition fullTextMatch(final Table<?> table, final String name, final String term) {

        final Field<?> column = DSL.field(DSL.name(table.getName(), toSnakeCase(name)));
        return DSL.condition("{0} @@ plainto_tsquery('english', {1})", column, DSL.val(term));
    }

    @SuppressWarnings("unchecked")
    private static Field<Object> field(final Table<?> table, final String name) {

        if (name.indexOf('.') >= 0) {

            return (Field<Object>) foreignKey(table, name);
        }
        Field<?> resolved = table.field(name);

        if (resolved == null) {

            // A filter path is a Java property name; the column it selects is snake-cased, and the
            // synthetic full-text property (searchVector -> search_vector) is only ever the latter.
            resolved = table.field(toSnakeCase(name));
        }

        if (resolved == null) {

            throw new IllegalArgumentException("Unknown filter field '" + name + "' on table " + table.getName() + '.');
        }
        return (Field<Object>) resolved;
    }

    /**
     * Resolves the one nested path a row holds: a to-one relationship's
     * identifier, stored as the foreign-key column {@code <relationship>_id}.
     *
     * <p>
     * The generated filter names the relationship as {@code album.id}, a path
     * the JPA backend walks as a join; this table holds it as the column
     * {@code album_id}. Any deeper path would need a join this factory does not
     * build, and is refused with the reason rather than reaching SQL — the
     * generator does not offer one on this store.
     * </p>
     *
     * @param  table the table being filtered.
     * @param  path  the dotted filter path.
     * @return       the foreign-key column.
     */
    private static Field<?> foreignKey(final Table<?> table, final String path) {

        final int dot = path.indexOf('.');
        final String relationship = path.substring(0, dot);
        Field<?> column = null;

        if (ID_SEGMENT.equals(path.substring(dot + 1)) && !relationship.isEmpty()) {

            column = table.field(toSnakeCase(relationship) + FOREIGN_KEY_SUFFIX);
        }

        if (column == null) {

            throw new IllegalArgumentException("Nested filter path '"
                + path
                + "' is not supported on table "
                + table.getName()
                + ": a row holds a relationship as its foreign key, so only '<relationship>.id' can be filtered.");
        }
        return column;
    }

    /**
     * Converts a Java property name to the snake-case column the
     * generated schema carries.
     *
     * @param  name the property name.
     * @return      the column name.
     */
    private static String toSnakeCase(final String name) {

        final StringBuilder column = new StringBuilder(name.length() + 4);

        for (int index = 0; index < name.length(); index++) {

            final char character = name.charAt(index);

            if (Character.isUpperCase(character) && index > 0) {

                column.append('_');
            }
            column.append(Character.toLowerCase(character));
        }
        return column.toString();
    }
}
