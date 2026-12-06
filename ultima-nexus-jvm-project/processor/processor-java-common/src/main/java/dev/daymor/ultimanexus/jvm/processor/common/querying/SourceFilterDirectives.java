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

package dev.daymor.ultimanexus.jvm.processor.common.querying;

import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;

/**
 * Reads the per-property filter directives a user writes on an entity member,
 * from a language-neutral source model.
 *
 * <p>
 * Each directive is absent-tolerant: a property carrying no annotation answers
 * the same as one carrying the annotation's defaults, so the walker never has to
 * distinguish the two.
 * </p>
 *
 * {@snippet :
 *
 * boolean deep = SourceFilterDirectives.traversable(property);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SourceFilterDirectives {

    /** The per-property filter annotation. */
    private static final String FILTER_FQN = "dev.daymor.ultimanexus.jvm.annotation.Filter";

    /** The relationship annotation, consulted for the codegen flags. */
    private static final String RELATIONSHIP_FQN = "dev.daymor.ultimanexus.jvm.annotation.Relationship";

    /** The explicit operator-override attribute. */
    private static final String OPERATORS_ATTR = "operators";

    /** The deep-traversal opt-in attribute. */
    private static final String TRAVERSABLE_ATTR = "traversable";

    /** The relationship codegen-flag attribute. */
    private static final String GENERATE_ATTR = "generate";

    /**
     * The codegen flag that registers a singular relationship's identifier path.
     *
     * <p>
     * The cardinality flags carry no filter-side meaning on a singular
     * relationship: an entity-level count combined with the identifier path this
     * flag registers already answers the same questions, so only the finder flag
     * widens the filter surface.
     * </p>
     */
    private static final String FIND_FLAG = "FIND";

    private SourceFilterDirectives() {

        // Not instantiable
    }

    /**
     * Indicates whether the user opted this property into deep traversal.
     *
     * @param  property the property to read
     * @return          {@code true} when deep traversal was requested
     */
    static boolean traversable(final SourceProperty property) {

        return property.annotation(FILTER_FQN)
            .flatMap(filter -> filter.booleanValue(TRAVERSABLE_ATTR))
            .orElse(Boolean.FALSE);
    }

    /**
     * Indicates whether the property carries {@code @Filter}. On a to-one
     * relationship that registers the relationship's identifier — the foreign
     * key the row holds — as a filter path, so {@code @Filter} is never inert.
     *
     * @param  property the property to read
     * @return          {@code true} when {@code @Filter} is present
     */
    static boolean filtered(final SourceProperty property) {

        return property.hasAnnotation(FILTER_FQN);
    }

    /**
     * Indicates whether the relationship exposes finders, which registers its
     * identifier as a filter path on the declaring entity.
     *
     * @param  property the property to read
     * @return          {@code true} when the finder flag is declared
     */
    static boolean exposesFinders(final SourceProperty property) {

        return property.annotation(RELATIONSHIP_FQN)
            .map(relationship -> relationship.enumArrayValue(GENERATE_ATTR).contains(FIND_FLAG))
            .orElse(Boolean.FALSE);
    }

    /**
     * Returns the operators the user declared for this property, replacing the
     * type-driven defaults entirely when non-empty.
     *
     * @param  property the property to read
     * @return          the declared operator names, or an empty list
     */
    static List<String> operatorOverrides(final SourceProperty property) {

        return property.annotation(FILTER_FQN).map(filter -> filter.enumArrayValue(OPERATORS_ATTR)).orElseGet(List::of);
    }
}
