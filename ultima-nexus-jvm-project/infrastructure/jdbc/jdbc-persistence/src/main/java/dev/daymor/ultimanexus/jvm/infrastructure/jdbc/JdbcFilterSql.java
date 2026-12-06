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

package dev.daymor.ultimanexus.jvm.infrastructure.jdbc;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.mapping.RelationalPersistentProperty;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.LikePatterns;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.SqlIdentifiers;

/**
 * Renders a {@link FilterRequest} into a SQL {@code WHERE} fragment with
 * its values bound as named parameters, for the one statement the Spring
 * Data JDBC backend composes itself.
 *
 * <p>
 * The framework's filtered find and count surfaces go through Spring Data's
 * {@code Query} API, which binds values for them. The aggregate surface
 * cannot: {@code Query} has no grouping vocabulary, so that statement is
 * composed as SQL — and this renderer keeps it injection-safe. Column names
 * come from the mapping metadata (a criterion naming no mapped property is
 * rejected) and every value becomes a {@code :p<n>} placeholder, so no
 * request-supplied text is ever concatenated into the statement.
 * </p>
 *
 * {@snippet :
 *
 * JdbcFilterSql rendered = JdbcFilterSql.render(mappedEntity, filter);
 *
 * jdbc.queryForList(sqlBuilder.build(aggregate, rendered.whereClause()), rendered.parameters());
 * }
 *
 * @param  whereClause the SQL predicate, empty when the filter is empty.
 * @param  parameters  the bound values, keyed by placeholder name.
 * @author             Malcolm Rozé
 * @see                JdbcAggregateSqlBuilder
 * @since              0.9.0
 */
record JdbcFilterSql(String whereClause, Map<String, @Nullable Object> parameters) {

    /** The named-parameter prefix. */
    private static final String PARAM_PREFIX = "p";

    /** The SQL conjunction keyword. */
    private static final String AND = " AND ";

    /** The SQL disjunction keyword. */
    private static final String OR = " OR ";

    /** The SQL null test. */
    private static final String IS_NULL = " IS NULL";

    /** The SQL not-null test. */
    private static final String IS_NOT_NULL = " IS NOT NULL";

    /** The opening of a membership test. */
    private static final String IN_OPEN = " IN (";

    /** The opening of a negated membership test. */
    private static final String NOT_IN_OPEN = " NOT IN (";

    /** The placeholder name the owner a scope matches is bound under, outside the {@code p<n>} sequence. */
    private static final String OWNER_PARAM = "scopeOwner";

    /** The comparison of a column with a bound parameter. */
    private static final String EQUALS_PARAM = " = :";

    /** The bind name of the identifiers of the rows other subjects granted the subject. */
    private static final String GRANTED_PARAM = "scopeGranted";

    /** The placeholder name the visible value of the soft-delete flag is bound under. */
    private static final String VISIBLE_PARAM = "visibleState";

    /** The placeholder name the caller's tenant is bound under, outside the {@code p<n>} sequence. */
    private static final String TENANT_PARAM = "scopeTenant";

    /** The suffix of the filter path naming a to-one relationship's identifier. */
    private static final String ID_SUFFIX = ".id";

    /** The property every mapped aggregate's identifier is exposed under. */
    private static final String ID_PROPERTY = "id";

    /** The opening of a case-folding wrapper. */
    private static final String LOWER_OPEN = "LOWER(";

    /** The comparison symbol of each operator that renders as a plain comparison. */
    private static final Map<Operator, String> COMPARISONS = Map.of(Operator.EQ, "=", Operator.NEQ, "<>", Operator.GT,
        ">", Operator.GTE, ">=", Operator.LT, "<", Operator.LTE, "<=", Operator.I_EQ, "=", Operator.I_NEQ, "<>");

    /** The operators whose predicate is the negation of its positive twin. */
    private static final Set<Operator> NEGATED_OPERATORS
        = EnumSet.of(Operator.NEQ, Operator.I_NEQ, Operator.NOT_IN, Operator.NOT_BETWEEN, Operator.NOT_LIKE,
            Operator.NOT_STARTS_WITH, Operator.NOT_ENDS_WITH, Operator.NOT_CONTAINS, Operator.NOT_I_LIKE,
            Operator.NOT_I_STARTS_WITH, Operator.NOT_I_ENDS_WITH, Operator.NOT_I_CONTAINS);

    /** The operators that fold both sides of the comparison to lower case. */
    private static final Set<Operator> CASE_INSENSITIVE_OPERATORS = EnumSet.of(Operator.I_EQ, Operator.I_NEQ,
        Operator.I_LIKE, Operator.I_STARTS_WITH, Operator.I_ENDS_WITH, Operator.I_CONTAINS, Operator.NOT_I_LIKE,
        Operator.NOT_I_STARTS_WITH, Operator.NOT_I_ENDS_WITH, Operator.NOT_I_CONTAINS);

    /**
     * Renders the filter into a predicate and its bound parameters.
     *
     * @param  entity                   the mapped entity supplying column
     *                                  names.
     * @param  filter                   the framework filter request.
     * @return                          the rendered predicate and its
     *                                  parameters.
     * @throws IllegalArgumentException when a criterion names no mapped
     *                                  property.
     */
    static JdbcFilterSql render(final RelationalPersistentEntity<?> entity, final FilterRequest filter) {

        if (filter.criteria().isEmpty()) {

            return new JdbcFilterSql("", Map.of());
        }
        final List<String> predicates = new ArrayList<>(filter.criteria().size());
        final Map<String, @Nullable Object> parameters = new LinkedHashMap<>();

        for (final FilterCriterion criterion: filter.criteria()) {

            predicates.add(predicate(entity, criterion, parameters));
        }
        final String joiner;

        if (filter.combineWithOr()) {

            joiner = OR;
        } else {

            joiner = AND;
        }
        return new JdbcFilterSql(String.join(joiner, predicates), parameters);
    }

    /**
     * Confines the rendered filter to the rows a soft delete has not hidden.
     *
     * <p>
     * Both sides are parenthesised, as for {@link #ownedBy}: a filter combined with {@code OR} would otherwise
     * let every row matching an earlier term come back whatever its flag.
     * </p>
     *
     * @param  entity the mapped entity supplying the soft-delete flag column.
     * @return        the confined fragment.
     */
    JdbcFilterSql visibleOnly(final RelationalPersistentEntity<?> entity) {

        final Map<String, @Nullable Object> bound = new LinkedHashMap<>(parameters);
        bound.put(VISIBLE_PARAM, Boolean.FALSE);
        final String visible = column(entity, JdbcSoftDelete.DELETED) + EQUALS_PARAM + VISIBLE_PARAM;

        if (whereClause.isEmpty()) {

            return new JdbcFilterSql(visible, bound);
        }
        return new JdbcFilterSql('(' + whereClause + ')' + AND + visible, bound);
    }

    /**
     * Confines the rendered filter to the rows of one tenant.
     *
     * <p>
     * Both sides are parenthesised, as for {@link #ownedBy}: a filter combined with {@code OR} would otherwise
     * let every row matching an earlier term come back whichever tenant it belongs to.
     * </p>
     *
     * @param  column the quoted tenant column.
     * @param  tenant the tenant every row must belong to.
     * @return        the confined fragment.
     */
    JdbcFilterSql tenantOnly(final String column, final String tenant) {

        final Map<String, @Nullable Object> bound = new LinkedHashMap<>(parameters);
        bound.put(TENANT_PARAM, tenant);
        final String confined = column + EQUALS_PARAM + TENANT_PARAM;

        if (whereClause.isEmpty()) {

            return new JdbcFilterSql(confined, bound);
        }
        return new JdbcFilterSql('(' + whereClause + ')' + AND + confined, bound);
    }

    /**
     * Narrows the rendered filter to the rows a subject may reach.
     *
     * <p>
     * Both sides are parenthesised: the filter may be a disjunction, and an
     * owner predicate joined to it without parentheses would bind only to its
     * last term — every row matching an earlier term would come back whoever
     * owned it.
     * </p>
     *
     * @param  entity            the mapped entity supplying the owner column.
     * @param  scope             the rows the subject may reach.
     * @param  ownerProperty     the mapped property holding a row's owner.
     * @param  publishedProperty the mapped property holding the published flag,
     *                           empty when rows cannot be published.
     * @return                   the narrowed fragment.
     */
    JdbcFilterSql ownedBy(
        final RelationalPersistentEntity<?> entity, final OwnershipScope scope, final String ownerProperty,
        final String publishedProperty) {

        return ownedBy(entity, scope, ownerProperty, publishedProperty, "");
    }

    /**
     * Narrows the rendered filter to the rows a subject may reach, including the rows naming the subject in a
     * second-subject property and the rows other subjects granted the subject.
     *
     * @param  entity            the mapped entity supplying the owner column.
     * @param  scope             the rows the subject may reach.
     * @param  ownerProperty     the mapped property holding a row's owner.
     * @param  publishedProperty the mapped property holding the published flag, empty when rows cannot be
     *                           published.
     * @param  partyProperty     the mapped property holding the second subject, empty when the entity has none.
     * @return                   the narrowed fragment.
     */
    JdbcFilterSql ownedBy(
        final RelationalPersistentEntity<?> entity, final OwnershipScope scope, final String ownerProperty,
        final String publishedProperty, final String partyProperty) {

        final Map<String, @Nullable Object> bound = new LinkedHashMap<>(parameters);
        final String owner = '('
            + ownerPredicate(column(entity, ownerProperty), publishedColumn(entity, scope, publishedProperty),
                party(entity, partyProperty), idColumn(entity, scope), scope, bound)
            + ')';

        if (whereClause.isEmpty()) {

            return new JdbcFilterSql(owner, bound);
        }
        return new JdbcFilterSql('(' + whereClause + ')' + AND + owner, bound);
    }

    /**
     * Narrows the rendered filter to the rows whose parent a subject may reach.
     *
     * <p>
     * The parent is selected in a sub-select on its own table with the parent's
     * owner predicate, so the entity needs no owner column of its own. Both sides
     * are parenthesised, as for {@link #ownedBy}.
     * </p>
     *
     * @param  entity                  the mapped entity supplying the foreign-key column.
     * @param  scope                   the parent rows the subject may reach.
     * @param  foreignKeyProperty      the mapped property pointing at the parent.
     * @param  parent                  the mapped parent entity.
     * @param  parentOwnerProperty     the parent's mapped property holding its owner.
     * @param  parentPublishedProperty the parent's mapped property holding the published
     *                                 flag, empty when its rows cannot be published.
     * @return                         the narrowed fragment.
     */
    JdbcFilterSql ownedThrough(
        final RelationalPersistentEntity<?> entity, final OwnershipScope scope, final String foreignKeyProperty,
        final RelationalPersistentEntity<?> parent, final String parentOwnerProperty,
        final String parentPublishedProperty) {

        return ownedThrough(entity, scope, foreignKeyProperty, parent, parentOwnerProperty, parentPublishedProperty,
            "");
    }

    /**
     * Narrows the rendered filter to the rows whose parent a subject may reach, the parent's second subject and
     * the grants on the parent included.
     *
     * @param  entity                  the mapped entity supplying the foreign-key column.
     * @param  scope                   the parent rows the subject may reach.
     * @param  foreignKeyProperty      the mapped property pointing at the parent.
     * @param  parent                  the mapped parent entity.
     * @param  parentOwnerProperty     the parent's mapped property holding its owner.
     * @param  parentPublishedProperty the parent's mapped property holding the published flag, empty when its
     *                                 rows cannot be published.
     * @param  parentPartyProperty     the parent's mapped property holding its second subject, empty when none.
     * @return                         the narrowed fragment.
     */
    JdbcFilterSql ownedThrough(
        final RelationalPersistentEntity<?> entity, final OwnershipScope scope, final String foreignKeyProperty,
        final RelationalPersistentEntity<?> parent, final String parentOwnerProperty,
        final String parentPublishedProperty, final String parentPartyProperty) {

        final Map<String, @Nullable Object> bound = new LinkedHashMap<>(parameters);
        final String parents = "SELECT "
            + SqlIdentifiers.quoted(parent.getRequiredIdProperty().getColumnName().getReference())
            + " FROM "
            + SqlIdentifiers.quoted(parent.getTableName().getReference())
            + " WHERE "
            + ownerPredicate(column(parent, parentOwnerProperty),
                publishedColumn(parent, scope, parentPublishedProperty), party(parent, parentPartyProperty),
                idColumn(parent, scope), scope, bound);
        final String reachable = '(' + column(entity, foreignKeyProperty) + IN_OPEN + parents + "))";

        if (whereClause.isEmpty()) {

            return new JdbcFilterSql(reachable, bound);
        }
        return new JdbcFilterSql('(' + whereClause + ')' + AND + reachable, bound);
    }

    private static String publishedColumn(
        final RelationalPersistentEntity<?> entity, final OwnershipScope scope, final String publishedProperty) {

        if (scope.includesPublished() && !publishedProperty.isEmpty()) {

            return column(entity, publishedProperty);
        }
        return "";
    }

    // The identifier column matters only to a scope carrying granted rows.
    private static String idColumn(final RelationalPersistentEntity<?> entity, final OwnershipScope scope) {

        if (scope.grantedIds().isEmpty()) {

            return "";
        }
        return column(entity, ID_PROPERTY);
    }

    private static String party(final RelationalPersistentEntity<?> entity, final String partyProperty) {

        if (partyProperty.isEmpty()) {

            return "";
        }
        return column(entity, partyProperty);
    }

    // A scope bound to nobody and admitting nothing else holds for no row: null is neither equal nor unequal
    // to anything, so the closed pair excludes even the unowned rows a bare IS NULL would have admitted.
    private static String ownerPredicate(
        final String column, final String publishedColumn, final String partyColumn, final String idColumn,
        final OwnershipScope scope, final Map<String, @Nullable Object> bound) {

        final List<String> reachable = new ArrayList<>(namedSubjects(column, partyColumn, idColumn, scope, bound));

        if (scope.includesShared()) {

            reachable.add(column + IS_NULL);
        }

        if (!publishedColumn.isEmpty()) {

            reachable.add(publishedColumn + " = TRUE");
        }

        if (reachable.isEmpty()) {

            return column + IS_NULL + AND + column + IS_NOT_NULL;
        }
        return String.join(OR, reachable);
    }

    // The rows naming the subject as owner or as second subject, and the rows other subjects granted the subject.
    private static List<String> namedSubjects(
        final String column, final String partyColumn, final String idColumn, final OwnershipScope scope,
        final Map<String, @Nullable Object> bound) {

        final List<String> named = new ArrayList<>();
        final Object owner = scope.owner();

        if (owner != null) {

            bound.put(OWNER_PARAM, owner);
        }

        if (owner != null && !scope.excludesOwner()) {

            named.add(column + EQUALS_PARAM + OWNER_PARAM);
        }

        if (owner != null && scope.includesParty() && !partyColumn.isEmpty()) {

            named.add(partyColumn + EQUALS_PARAM + OWNER_PARAM);
        }

        if (!scope.grantedIds().isEmpty()) {

            bound.put(GRANTED_PARAM, scope.grantedIds());
            named.add(idColumn + IN_OPEN + ':' + GRANTED_PARAM + ')');
        }
        return named;
    }

    private static String predicate(
        final RelationalPersistentEntity<?> entity, final FilterCriterion criterion,
        final Map<String, @Nullable Object> parameters) {

        final String column = column(entity, criterion.field());
        final Operator operator = criterion.operator();

        return switch (operator.arity()) {

            case NULLARY -> column + nullaryPredicate(operator);
            case VARIADIC -> column + variadicPredicate(operator) + placeholders(criterion.values(), parameters) + ')';
            case BINARY -> between(column, criterion, parameters, NEGATED_OPERATORS.contains(operator));
            case UNARY -> unaryPredicate(column, criterion, operator, parameters);
        };
    }

    private static String nullaryPredicate(final Operator operator) {

        if (operator == Operator.IS_NULL) {

            return IS_NULL;
        }
        return IS_NOT_NULL;
    }

    private static String variadicPredicate(final Operator operator) {

        if (NEGATED_OPERATORS.contains(operator)) {

            return NOT_IN_OPEN;
        }
        return IN_OPEN;
    }

    private static String unaryPredicate(
        final String column, final FilterCriterion criterion, final Operator operator,
        final Map<String, @Nullable Object> parameters) {

        final boolean ignoreCase = CASE_INSENSITIVE_OPERATORS.contains(operator);
        final String comparison = COMPARISONS.get(operator);

        if (comparison == null) {

            return like(column, pattern(criterion, operator), parameters, NEGATED_OPERATORS.contains(operator),
                ignoreCase);
        }

        if (ignoreCase) {

            return LOWER_OPEN
                + column
                + ") "
                + comparison
                + ' '
                + LOWER_OPEN
                + bind(single(criterion), parameters)
                + ')';
        }
        return column + ' ' + comparison + ' ' + bind(single(criterion), parameters);
    }

    private static String between(
        final String column, final FilterCriterion criterion, final Map<String, @Nullable Object> parameters,
        final boolean negated) {

        final String clause = column
            + " BETWEEN "
            + bind(criterion.values().get(0), parameters)
            + AND
            + bind(criterion.values().get(1), parameters);

        if (negated) {

            return "NOT (" + clause + ")";
        }
        return clause;
    }

    private static String like(
        final String column, final @Nullable Object value, final Map<String, @Nullable Object> parameters,
        final boolean negated, final boolean ignoreCase) {

        final String keyword;

        if (negated) {

            keyword = " NOT LIKE ";
        } else {

            keyword = " LIKE ";
        }

        if (ignoreCase) {

            return LOWER_OPEN + column + ')' + keyword + LOWER_OPEN + bind(value, parameters) + ')';
        }
        return column + keyword + bind(value, parameters);
    }

    private static @Nullable Object pattern(final FilterCriterion criterion, final Operator operator) {

        final Object value = single(criterion);

        if (value == null) {

            return null;
        }
        return LikePatterns.apply(operator, value.toString());
    }

    private static @Nullable Object single(final FilterCriterion criterion) {

        if (criterion.values().isEmpty()) {

            return null;
        }
        return criterion.values().get(0);
    }

    private static
        String placeholders(final List<@Nullable Object> values, final Map<String, @Nullable Object> parameters) {

        final List<String> bound = new ArrayList<>(values.size());

        for (final Object value: values) {

            bound.add(bind(value, parameters));
        }
        return String.join(", ", bound);
    }

    private static String bind(final @Nullable Object value, final Map<String, @Nullable Object> parameters) {

        final String name = PARAM_PREFIX + parameters.size();

        // An enum is stored by name, in a text column; the driver cannot infer a SQL type for the constant.
        if (value instanceof Enum<?> constant) {

            parameters.put(name, constant.name());
        } else {

            parameters.put(name, value);
        }
        return ':' + name;
    }

    // A to-one is held as its foreign key, so the filter path <relationship>.id names the relationship's own column.
    private static String foreignKeyOwner(final String field) {

        if (field.endsWith(ID_SUFFIX) && field.indexOf('.') == field.length() - ID_SUFFIX.length()) {

            return field.substring(0, field.length() - ID_SUFFIX.length());
        }
        return field;
    }

    // The criterion's field is untrusted input, so it is resolved through the mapping metadata and
    // rejected when it names no mapped property; only the mapping's own column name reaches the SQL.
    private static String column(final RelationalPersistentEntity<?> entity, final String field) {

        final RelationalPersistentProperty property = entity.getPersistentProperty(foreignKeyOwner(field));

        if (property == null) {

            throw new IllegalArgumentException("Unknown aggregate filter field: " + field);
        }
        return SqlIdentifiers.quoted(property.getColumnName().getReference());
    }
}
