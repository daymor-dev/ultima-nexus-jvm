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

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;

import dev.daymor.ultimanexus.jvm.infrastructure.relational.FullTextSearch;

/**
 * Resolves the ids matching a PostgreSQL full-text search, ordered by
 * relevance.
 *
 * <p>
 * The framework models full-text search as a {@code MATCHES} criterion over
 * the generated {@code search_vector} column, and ranks it with the
 * synthetic {@code _searchRank} sort key. Neither is expressible through
 * Spring Data's {@code Query} API — it has no {@code tsvector} comparator
 * and no computed-expression ordering — so the match is resolved here as
 * SQL, and the rows themselves are then loaded through the mapped path by
 * id. That keeps the one hand-written statement down to a single indexed
 * column and leaves row mapping to Spring Data.
 * </p>
 *
 * <p>
 * The search term is always bound as a parameter, never concatenated:
 * {@code plainto_tsquery} takes it as a value, so a term carrying SQL or
 * tsquery syntax is treated as plain words.
 * </p>
 *
 * {@snippet :
 *
 * List<Object> ids = new JdbcFullTextSearch(jdbc, mappedEntity).matchingIds(term, true);
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcQueryExecutor
 * @since  0.9.0
 */
final class JdbcFullTextSearch {

    /** The named-parameter operations the statement is run through. */
    private final NamedParameterJdbcOperations jdbc;

    /** Supplies the mapping metadata for the table and id column names. */
    private final Supplier<RelationalPersistentEntity<?>> entity;

    /**
     * Creates a search bound to the operations and mapped entity.
     *
     * @param jdbcOperations the named-parameter operations.
     * @param mappedEntity   supplies the mapped entity being searched.
     */
    JdbcFullTextSearch(
        final NamedParameterJdbcOperations jdbcOperations, final Supplier<RelationalPersistentEntity<?>> mappedEntity) {

        this.jdbc = jdbcOperations;
        this.entity = mappedEntity;
    }

    /**
     * Returns the ids of the rows whose document matches the term, most
     * relevant first when ranking is asked for.
     *
     * @param  term      the user's search term.
     * @param  rankOrder whether to order by descending relevance.
     * @return           the matching ids, in the requested order.
     */
    List<Object> matchingIds(final String term, final boolean rankOrder) {

        final RelationalPersistentEntity<?> mapped = entity.get();
        final String sql;

        if (rankOrder) {

            sql = FullTextSearch.rankedMatchingIdsSql(mapped);
        } else {

            sql = FullTextSearch.matchingIdsSql(mapped);
        }
        return jdbc.queryForList(sql, Map.of(FullTextSearch.TERM_PARAM, term), Object.class);
    }
}
