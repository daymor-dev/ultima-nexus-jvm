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

/**
 * Functional test interfaces for the PostgreSQL full-text search
 * surface.
 *
 * <p>
 * Provides {@link FTFullTextSearchTest} — default tests asserting that
 * an entity opting into full-text search (via {@code @Searchable}
 * fields or {@code @Schema(searchable = ...)}) exposes the
 * {@code searchVectorMatches} filter component on its {@code findAll}
 * endpoint (compiled to a {@code search_vector @@ plainto_tsquery(...)}
 * predicate) and the synthetic {@code _searchRank} sort key (compiled
 * to {@code ORDER BY ts_rank(...)}).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.functional.spring.fulltext;

import org.jspecify.annotations.NullMarked;
