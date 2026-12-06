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

package dev.daymor.ultimanexus.jvm.processor.common.projection;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import com.squareup.javapoet.ClassName;

/**
 * Resolved metadata for one projection record listed in
 * {@code @Queryable(projections = {...})}.
 *
 * <p>
 * Carries everything the projection generators need: the
 * projection record's class name, the two REST path segments it
 * contributes ({@code "summaries"} for {@code GET /companies/summaries}
 * and {@code "summary"} for {@code GET /companies/{id}/summary}),
 * the ordered list of {@link ProjectionColumn}s mapping each
 * record component to its JPQL select expression, and the set of
 * singular relationships those expressions reach (so the generated
 * {@code @Query} can emit the matching {@code LEFT JOIN}s).
 * </p>
 *
 * {@snippet :
 *
 * ProjectionDescriptor d = new ProjectionDescriptor(ClassName.get("com.example", "CompanySummary"), "summaries",
 *     "summary", List.of(new ProjectionColumn("id", "c.id"), new ProjectionColumn("name", "c.name")), Set.of());
 *
 * String name = d.projectionSimpleName(); // "CompanySummary"
 * }
 *
 * @param  projectionType    the projection record's class name.
 * @param  collectionSegment the collection-endpoint path segment
 *                           ({@code "summaries"}).
 * @param  byIdSegment       the by-id-endpoint path segment
 *                           ({@code "summary"}).
 * @param  columns           the ordered record-component →
 *                           select-expression mappings;
 *                           defensively copied; never empty.
 * @param  joinRelationships the singular relationship names whose
 *                           join aliases appear in {@code columns}
 *                           select expressions; defensively
 *                           copied; iteration order preserved.
 * @author                   Malcolm Rozé
 * @since                    0.9.0
 */
public record ProjectionDescriptor(
    ClassName projectionType, String collectionSegment, String byIdSegment, List<ProjectionColumn> columns,
    Set<String> joinRelationships) {

    /**
     * Canonical constructor performing null validation and
     * defensively copying {@code columns} and
     * {@code joinRelationships}.
     */
    public ProjectionDescriptor {

        Objects.requireNonNull(projectionType, "projectionType");
        Objects.requireNonNull(collectionSegment, "collectionSegment");
        Objects.requireNonNull(byIdSegment, "byIdSegment");
        Objects.requireNonNull(columns, "columns");
        Objects.requireNonNull(joinRelationships, "joinRelationships");
        columns = Collections.unmodifiableList(new ArrayList<>(columns));
        joinRelationships = Collections.unmodifiableSet(new LinkedHashSet<>(joinRelationships));
    }

    /**
     * Returns the projection record's simple name, used by the
     * generators to derive companion class names
     * ({@code {ProjectionSimpleName}Repository},
     * {@code {ProjectionSimpleName}Service}, ...).
     *
     * @return the projection record simple name.
     */
    public String projectionSimpleName() {

        return projectionType.simpleName();
    }
}
