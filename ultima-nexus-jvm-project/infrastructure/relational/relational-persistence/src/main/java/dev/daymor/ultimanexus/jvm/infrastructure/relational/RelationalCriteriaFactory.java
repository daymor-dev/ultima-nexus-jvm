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

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.data.relational.core.query.Criteria;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;

/**
 * Translates a framework-agnostic {@link FilterRequest} into a Spring Data
 * {@link Criteria} for the reactive R2DBC backend.
 *
 * <p>
 * This is the reactive read-side boundary where the framework's neutral
 * filter model — a list of {@link FilterCriterion} combined with AND or OR
 * — meets Spring Data's relational {@link Criteria} DSL. Each criterion's
 * {@link Operator} maps to the equivalent {@code Criteria} comparison; the
 * column is referenced by its snake-case name, matching the column names
 * the generated migration (and therefore the mapped entity) carries.
 * Because the translation never mentions a JPA entity, it proves the
 * relational query surface — reactive R2DBC and blocking JDBC alike — is no
 * more ORM-shaped than the jOOQ one.
 * </p>
 *
 * <p>
 * The operators the {@code Criteria} API expresses directly are supported:
 * equality and inequality, the four orderings, range via {@code BETWEEN}
 * (decomposed to {@code >=} and {@code <=} because {@code Criteria} has no
 * native {@code BETWEEN}), set membership, the prefix / suffix / substring
 * {@code LIKE} forms with their negated and case-insensitive variants, and
 * null tests. Operators the {@code Criteria} API does not model —
 * collection-cardinality and regular-expression matching — are rejected with
 * a clear message rather than silently mistranslated; the generator does not
 * offer a collection criterion on these stores in the first place.
 * </p>
 *
 * {@snippet :
 * Criteria criteria
 *     = RelationalCriteriaFactory.toCriteria(FilterRequest.of(FilterCriterion.of("reference", Operator.EQ, "REF-1")));
 *
 * r2dbcEntityTemplate.select(Query.query(criteria).as(AccountEntity.class));
 * }
 *
 * @author Malcolm Rozé
 * @see    "R2dbcQueryExecutor"
 * @since  0.9.0
 */
public final class RelationalCriteriaFactory {

    /** The only segment a relationship path may end in: the related row's identifier. */
    private static final String ID_SEGMENT = "id";

    /** How the generated migrations name a relationship's foreign-key column. */
    private static final String FOREIGN_KEY_SUFFIX = "_id";

    private RelationalCriteriaFactory() {

        // Not instantiable
    }

    /**
     * Translates the filter request into a single {@link Criteria},
     * combining the criteria with OR when
     * {@link FilterRequest#combineWithOr()} is set and AND otherwise. An
     * empty request yields {@link Criteria#empty()}, which matches every
     * row.
     *
     * <p>
     * A full-text ({@code MATCHES}) criterion is refused: it is not a
     * {@code Criteria} predicate, and dropping it would return every row for a
     * search. A backend that resolves full-text search itself calls
     * {@link #toCriteriaWithoutFullText(FilterRequest)}.
     * </p>
     *
     * @param  filter the framework filter request.
     * @return        the equivalent Spring Data criteria.
     */
    public static Criteria toCriteria(final FilterRequest filter) {

        for (final FilterCriterion criterion: filter.criteria()) {

            if (criterion.operator() == Operator.MATCHES) {

                throw new IllegalArgumentException("Full-text search (MATCHES on field '"
                    + criterion.field()
                    + "') is not supported by this query: it is resolved only by a search-aware find. Remove the"
                    + " criterion or use the list endpoint.");
            }
        }
        return toCriteriaWithoutFullText(filter);
    }

    /**
     * Translates the filter request like {@link #toCriteria(FilterRequest)},
     * leaving its {@code MATCHES} criterion out for the caller to resolve
     * with {@link FullTextTerm} and {@link FullTextSearch}.
     *
     * @param  filter the framework filter request.
     * @return        the criteria of every non full-text criterion.
     */
    public static Criteria toCriteriaWithoutFullText(final FilterRequest filter) {

        final List<Criteria> conditions = new ArrayList<>(filter.criteria().size());

        for (final FilterCriterion criterion: filter.criteria()) {

            if (criterion.operator() != Operator.MATCHES) {

                conditions.add(predicate(criterion));
            }
        }

        if (conditions.isEmpty()) {

            return Criteria.empty();
        }

        if (filter.combineWithOr()) {

            return disjunction(conditions);
        }
        return Criteria.from(conditions);
    }

    @SuppressWarnings("PMD.CyclomaticComplexity")
    private static Criteria predicate(final FilterCriterion criterion) {

        final Criteria.CriteriaStep step = Criteria.where(column(criterion.field()));
        final List<@Nullable Object> values = criterion.values();

        return switch (criterion.operator()) {

            case EQ -> step.is(requireValue(values, 0));
            case NEQ -> step.not(requireValue(values, 0));
            case GT -> step.greaterThan(requireValue(values, 0));
            case GTE -> step.greaterThanOrEquals(requireValue(values, 0));
            case LT -> step.lessThan(requireValue(values, 0));
            case LTE -> step.lessThanOrEquals(requireValue(values, 0));
            case BETWEEN -> between(column(criterion.field()), requireValue(values, 0), requireValue(values, 1));
            case IN -> step.in(values);
            case NOT_IN -> step.notIn(values);
            case IS_NULL -> step.isNull();
            case IS_NOT_NULL -> step.isNotNull();
            case NOT_BETWEEN -> notBetween(column(criterion.field()), requireValue(values, 0), requireValue(values, 1));
            case LIKE, STARTS_WITH, ENDS_WITH, CONTAINS
                -> step.like(LikePatterns.apply(criterion.operator(), text(values, 0)));
            case NOT_LIKE, NOT_STARTS_WITH, NOT_ENDS_WITH, NOT_CONTAINS
                -> step.notLike(LikePatterns.apply(criterion.operator(), text(values, 0)));
            case I_EQ -> step.is(requireValue(values, 0)).ignoreCase(true);
            case I_NEQ -> step.not(requireValue(values, 0)).ignoreCase(true);
            case I_LIKE, I_STARTS_WITH, I_ENDS_WITH, I_CONTAINS
                -> step.like(LikePatterns.apply(criterion.operator(), text(values, 0))).ignoreCase(true);
            case NOT_I_LIKE, NOT_I_STARTS_WITH, NOT_I_ENDS_WITH, NOT_I_CONTAINS
                -> step.notLike(LikePatterns.apply(criterion.operator(), text(values, 0))).ignoreCase(true);
            default -> throw unsupported(criterion.operator(), criterion.field());
        };
    }

    /**
     * The column a filter field names.
     *
     * <p>
     * A scalar field is passed through: Spring Data maps the property to its
     * column through the entity's own mapping. A relationship is different —
     * the generated filter names it as {@code album.id}, a path the JPA
     * backend walks as a join but a relational row holds as the foreign-key
     * column {@code album_id}. Handed the dotted path, Spring Data renders it
     * verbatim into SQL as {@code "track".album.id}, which the database
     * rejects; so the one shape a row can answer is rewritten here, and every
     * other nested path is refused with the reason rather than reaching SQL.
     * </p>
     *
     * @param  field the field as the filter names it.
     * @return       the column to query.
     */
    static String column(final String field) {

        final int dot = field.indexOf('.');

        if (dot < 0) {

            return field;
        }
        final String relationship = field.substring(0, dot);
        final String rest = field.substring(dot + 1);

        if (!ID_SEGMENT.equals(rest) || relationship.isEmpty()) {

            throw new IllegalArgumentException("Nested filter path '"
                + field
                + "' is not supported on the relational backends: a row holds a relationship as its"
                + " foreign key, so only '<relationship>.id' can be filtered. Use the related resource's own"
                + " endpoint for anything deeper.");
        }

        return snakeCase(relationship) + FOREIGN_KEY_SUFFIX;
    }

    private static String snakeCase(final String camel) {

        final StringBuilder snake = new StringBuilder(camel.length() + 4);

        for (int index = 0; index < camel.length(); index++) {

            final char current = camel.charAt(index);

            if (Character.isUpperCase(current) && index > 0) {

                snake.append('_');
            }
            snake.append(Character.toLowerCase(current));
        }

        return snake.toString();
    }

    // Criteria.from(...) conjoins its arguments, and appending .or(empty()) to that conjunction does
    // not turn it into a disjunction — it ORs the whole AND against a no-op. The criteria must be
    // chained pairwise with .or() instead, which is what actually emits (a OR b OR c).
    private static Criteria disjunction(final List<Criteria> conditions) {

        Criteria combined = conditions.get(0);

        for (final Criteria condition: conditions.subList(1, conditions.size())) {

            combined = combined.or(condition);
        }
        return combined;
    }

    private static Criteria notBetween(final String field, final Object low, final Object high) {

        return Criteria.where(field).notBetween(low, high);
    }

    private static Criteria between(final String field, final Object low, final Object high) {

        return Criteria.where(field).greaterThanOrEquals(low).and(field).lessThanOrEquals(high);
    }

    private static IllegalArgumentException unsupported(final Operator operator, final String field) {

        return new IllegalArgumentException("Operator "
            + operator
            + " is not supported by the relational backends on field '"
            + field
            + "' — the Spring Data Criteria API does not model collection or regular-expression matching. Use a"
            + " scalar comparison instead.");
    }

    private static Object requireValue(final List<@Nullable Object> values, final int index) {

        if (index >= values.size()) {

            throw new IllegalArgumentException("Missing filter value at index " + index + '.');
        }
        final Object value = values.get(index);

        if (value == null) {

            throw new IllegalArgumentException("Filter value at index " + index + " must not be null.");
        }
        return value;
    }

    private static String text(final List<@Nullable Object> values, final int index) {

        return requireValue(values, index).toString();
    }
}
