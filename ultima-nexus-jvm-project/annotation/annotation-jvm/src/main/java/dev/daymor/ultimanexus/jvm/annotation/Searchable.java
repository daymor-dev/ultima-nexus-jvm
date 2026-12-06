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

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Includes a field in the entity's full-text search vector.
 *
 * <p>
 * Filtering answers "where field equals value"; full-text search
 * answers "find these words anywhere in these fields", ranked by
 * relevance. Marking a field {@code @Searchable} adds it to a stored
 * search vector that the database keeps up to date as rows are
 * written, and indexes that vector so the match is fast.
 * </p>
 *
 * <p>
 * Search is exposed as part of the entity's existing list endpoint
 * rather than as a separate one, so it composes with the filtering,
 * sorting, projection, and pagination already available there: match
 * with the {@code searchVectorMatches} filter, and order by relevance
 * with the {@code _searchRank} sort key. A search is therefore just
 * another list query, and can be combined with any other filter.
 * </p>
 *
 * <p>
 * The entity must also be {@link Queryable} with filtering enabled,
 * since the match is expressed as a filter on the list endpoint.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @PersistJpa
 * @Queryable(filterable = true)
 * public record Article(@Nullable UUID id, @Searchable String title, @Searchable String body) {}
 *
 * // GET /articles?searchVectorMatches=hexagonal architecture&sort=_searchRank,desc
 * }
 *
 * @author Malcolm Rozé
 * @see    Queryable
 * @since  0.9.0
 */
@Target({
    ElementType.TYPE, ElementType.FIELD, ElementType.RECORD_COMPONENT
})
@Retention(RetentionPolicy.CLASS)
public @interface Searchable {

    /**
     * The fields included in the search vector when the annotation is
     * placed on the type rather than on individual fields. Empty
     * includes every field that carries {@code @Searchable} itself.
     *
     * @return the searched field names.
     */
    String[] fields() default {};
}
