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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Resolved seed recipe for the {@code FTNamedProjectionsTest} mixin: one
 * {@link Projection} per projection record listed in
 * {@code @Queryable(projections = {...})}, each carrying the two REST
 * path segments and the ordered component names that become the
 * response JSON keys.
 *
 * @param  projections the declared projections, never empty
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
public record ProjectionsPlan(List<Projection> projections) {

    /**
     * Defensively copies the projection list.
     *
     * @param projections the declared projections
     */
    public ProjectionsPlan {

        Objects.requireNonNull(projections, "projections");
        projections = Collections.unmodifiableList(new ArrayList<>(projections));
    }

    /**
     * One projection record's endpoint shape.
     *
     * @param  byIdSegment       the by-id endpoint path segment (for
     *                           example {@code "summary"})
     * @param  collectionSegment the collection endpoint path segment
     *                           (for example {@code "summaries"})
     * @param  components        the projection component names in
     *                           declaration order
     * @author                   Malcolm Rozé
     * @since                    0.9.0
     */
    public record Projection(String byIdSegment, String collectionSegment, List<String> components) {

        /**
         * Defensively copies the component names.
         *
         * @param byIdSegment       the by-id endpoint path segment
         * @param collectionSegment the collection endpoint path segment
         * @param components        the projection component names
         */
        public Projection {

            Objects.requireNonNull(byIdSegment, "byIdSegment");
            Objects.requireNonNull(collectionSegment, "collectionSegment");
            components = List.copyOf(components);
        }
    }
}
