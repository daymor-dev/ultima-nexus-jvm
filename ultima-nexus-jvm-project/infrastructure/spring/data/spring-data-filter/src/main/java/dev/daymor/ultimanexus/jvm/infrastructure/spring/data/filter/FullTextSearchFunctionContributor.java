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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter;

import org.hibernate.boot.model.FunctionContributions;
import org.hibernate.boot.model.FunctionContributor;
import org.hibernate.query.sqm.function.SqmFunctionRegistry;
import org.hibernate.type.BasicTypeRegistry;
import org.hibernate.type.StandardBasicTypes;

/**
 * Registers PostgreSQL full-text search HQL / Criteria functions
 * with Hibernate's {@link SqmFunctionRegistry}.
 *
 * <p>
 * Two pattern-based functions are exposed so the
 * {@link CriterionPredicateFactory} {@code MATCHES} branch and the
 * sort-builder {@code _searchRank} hook can compile to portable
 * Criteria expressions:
 * </p>
 * <ul>
 * <li>{@code fts_matches(searchVector, queryString)} — returns
 * {@link Boolean}; renders as
 * {@code (?1 @@ plainto_tsquery('english', ?2))}.</li>
 * <li>{@code fts_rank(searchVector, queryString)} — returns
 * {@link Float}; renders as
 * {@code ts_rank(?1, plainto_tsquery('english', ?2))}.</li>
 * </ul>
 *
 * <p>
 * Discovered automatically by Hibernate via the
 * {@code META-INF/services/org.hibernate.boot.model.FunctionContributor}
 * service file. The contributions are inert unless an entity
 * exposes a {@code tsvector}-typed column and a query references
 * the {@code MATCHES} operator or the {@code _searchRank} sort
 * key.
 * </p>
 *
 * {@snippet :
 *
 * Predicate matches = builder.isTrue(
 *     builder.function("fts_matches", Boolean.class, root.get("searchVector"), builder.literal("rocket science")));
 * }
 *
 * @author Malcolm Rozé
 * @see    CriterionPredicateFactory
 * @since  0.9.0
 */
public final class FullTextSearchFunctionContributor implements FunctionContributor {

    /** The HQL / Criteria function name for the FTS match predicate. */
    public static final String FTS_MATCHES = "fts_matches";

    /** The HQL / Criteria function name for the FTS rank score. */
    public static final String FTS_RANK = "fts_rank";

    /**
     * Synthetic sort-key surfaced via {@code ?sort=_searchRank,desc}.
     *
     * <p>
     * When this key appears in an {@code Order}, the framework's
     * filtered-find repository fragment rewrites it to a JPA
     * {@code ORDER BY ts_rank(...) DESC} clause using the search
     * term carried by the matching {@code MATCHES} criterion on
     * the synthetic {@code searchVector} property. The key is
     * stripped from the Spring Data sort so the underlying SQL
     * stays well-formed.
     * </p>
     */
    public static final String SEARCH_RANK_SORT_KEY = "_searchRank";

    /** The PostgreSQL text search configuration used when parsing the query string. */
    private static final String TS_CONFIGURATION = "english";

    /** Trailing fragment shared by the matches and rank patterns: query-term cast + closing parens. */
    private static final String QUERY_FRAGMENT = "plainto_tsquery('" + TS_CONFIGURATION + "', cast(?2 as text))";

    /** Pattern argument for the FTS match function: {@code (?1 @@ plainto_tsquery('english', ?2))}. */
    private static final String MATCHES_PATTERN = "(?1 @@ " + QUERY_FRAGMENT + ")";

    /** Pattern argument for the FTS rank function: {@code ts_rank(?1, plainto_tsquery('english', ?2))}. */
    private static final String RANK_PATTERN = "ts_rank(?1, " + QUERY_FRAGMENT + ")";

    @Override
    public void contributeFunctions(final FunctionContributions functionContributions) {

        final SqmFunctionRegistry registry = functionContributions.getFunctionRegistry();
        final BasicTypeRegistry types = functionContributions.getTypeConfiguration().getBasicTypeRegistry();
        registry.patternDescriptorBuilder(FTS_MATCHES, MATCHES_PATTERN)
            .setExactArgumentCount(2)
            .setInvariantType(types.resolve(StandardBasicTypes.BOOLEAN))
            .register();
        registry.patternDescriptorBuilder(FTS_RANK, RANK_PATTERN)
            .setExactArgumentCount(2)
            .setInvariantType(types.resolve(StandardBasicTypes.FLOAT))
            .register();
    }
}
