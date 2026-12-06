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
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.mapping.RelationalPersistentProperty;
import org.springframework.data.relational.core.query.Criteria;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Sort;

/**
 * The PostgreSQL full-text search both relational backends share.
 *
 * <p>
 * A {@code MATCHES} criterion cannot be a Spring Data {@code Criteria}
 * predicate and the {@code _searchRank} sort key cannot be a computed
 * ordering, so each backend resolves the match as one id-selecting statement
 * over the generated {@code search_vector} column and folds the ids back into
 * the ordinary mapped query as an {@code IN}. This class owns the statement,
 * the fold and the relevance reordering, so the blocking JDBC and the
 * reactive R2DBC backend cannot disagree on the text-search configuration or
 * the term handling. The term is always a bound parameter, never
 * concatenated: {@code plainto_tsquery} treats it as plain words.
 * </p>
 *
 * {@snippet :
 *
 * String sql = FullTextSearch.rankedMatchingIdsSql(mappedEntity);
 *
 * // bind FullTextSearch.TERM_PARAM to the term, run the statement, then:
 * Criteria restricted = FullTextSearch.restrictToMatches(criteria, term, ids);
 * }
 *
 * @author Malcolm Rozé
 * @see    FullTextTerm
 * @since  0.9.0
 */
public final class FullTextSearch {

    /** The name of the parameter the statement binds the search term to. */
    public static final String TERM_PARAM = "term";

    /** The generated document column a {@code MATCHES} criterion searches. */
    private static final String SEARCH_VECTOR_COLUMN = "search_vector";

    /** The id property name, the join key the matched ids are folded back in with. */
    private static final String ID_PROPERTY = "id";

    /** Initial builder capacity: the match statement comfortably exceeds the default 16. */
    private static final int SQL_INITIAL_CAPACITY = 256;

    private FullTextSearch() {

        // Not instantiable
    }

    /**
     * Returns the statement selecting the ids of the rows whose document
     * matches the term, bound through {@link #TERM_PARAM}.
     *
     * @param  entity the mapped entity being searched.
     * @return        the SQL with a {@code :term} named parameter.
     */
    public static String matchingIdsSql(final RelationalPersistentEntity<?> entity) {

        return selectMatches(entity).toString();
    }

    /**
     * Returns the statement selecting the ids of the rows whose document
     * matches the term, most relevant first.
     *
     * @param  entity the mapped entity being searched.
     * @return        the SQL with a {@code :term} named parameter.
     */
    public static String rankedMatchingIdsSql(final RelationalPersistentEntity<?> entity) {

        final String vector = SqlIdentifiers.quoted(SEARCH_VECTOR_COLUMN);
        return selectMatches(entity).append(" ORDER BY ts_rank(")
            .append(vector)
            .append(", plainto_tsquery('english', :")
            .append(TERM_PARAM)
            .append(")) DESC")
            .toString();
    }

    private static StringBuilder selectMatches(final RelationalPersistentEntity<?> entity) {

        final String idColumn = SqlIdentifiers.quoted(entity.getRequiredIdProperty().getColumnName().getReference());
        final String table = SqlIdentifiers.quoted(entity.getTableName().getReference());
        final String vector = SqlIdentifiers.quoted(SEARCH_VECTOR_COLUMN);
        return new StringBuilder(SQL_INITIAL_CAPACITY).append("SELECT ")
            .append(idColumn)
            .append(" FROM ")
            .append(table)
            .append(" WHERE ")
            .append(vector)
            .append(" @@ plainto_tsquery('english', :")
            .append(TERM_PARAM)
            .append(')');
    }

    /**
     * Restricts the criteria to the ids a full-text search matched.
     *
     * <p>
     * An empty match yields a criterion that matches nothing rather than being
     * dropped, which would silently widen the query to every row.
     * </p>
     *
     * @param  criteria the criteria the caller's filter produced.
     * @param  term     the searched term, or {@code null} when the filter
     *                  searches nothing.
     * @param  matched  the ids the search matched.
     * @return          the restricted criteria.
     */
    public static
        Criteria restrictToMatches(final Criteria criteria, final @Nullable String term, final List<Object> matched) {

        if (term == null) {

            return criteria;
        }

        if (matched.isEmpty()) {

            final Criteria nothing = Criteria.where(ID_PROPERTY).isNull().and(ID_PROPERTY).isNotNull();
            return RelationalConjunction.conjoin(criteria, nothing);
        }
        return RelationalConjunction.conjoin(criteria, Criteria.where(ID_PROPERTY).in(matched));
    }

    /**
     * Returns whether the order ranks rows by full-text relevance.
     *
     * @param  <T>   the ordered type.
     * @param  order the requested order.
     * @return       {@code true} when the order names the search-rank key.
     */
    public static <T> boolean ranksByRelevance(final Order<T> order) {

        for (final Sort<? super T> sort: order) {

            if (RelationalSortFactory.SEARCH_RANK_SORT_KEY.equals(sort.property())) {

                return true;
            }
        }
        return false;
    }

    /**
     * Returns the rows reordered to match the relevance ranking.
     *
     * <p>
     * SQL gives no ordering guarantee for rows selected by an {@code IN}
     * list, and the {@code ts_rank} expression cannot be put in a
     * {@code Query}'s sort, so the rows are ordered here against the ranked
     * id list the match returned.
     * </p>
     *
     * @param  <E>    the mapped entity type.
     * @param  rows   the rows as the database returned them.
     * @param  ranked the matching ids, most relevant first.
     * @param  entity the mapped entity supplying the id property.
     * @return        the rows in descending relevance order.
     */
    public static <E> List<E> orderByRelevance(
        final List<E> rows, final List<Object> ranked, final RelationalPersistentEntity<?> entity) {

        final Map<Object, Integer> rank = new LinkedHashMap<>(ranked.size());

        for (int i = 0; i < ranked.size(); i++) {

            rank.put(ranked.get(i), i);
        }
        final RelationalPersistentProperty idProperty = entity.getRequiredIdProperty();
        final List<E> ordered = new ArrayList<>(rows);
        ordered
            .sort(Comparator.comparingInt(row -> rank.getOrDefault(idOf(row, entity, idProperty), Integer.MAX_VALUE)));
        return ordered;
    }

    private static @Nullable Object idOf(
        final Object row, final RelationalPersistentEntity<?> entity, final RelationalPersistentProperty idProperty) {

        return entity.getPropertyAccessor(row).getProperty(idProperty);
    }
}
