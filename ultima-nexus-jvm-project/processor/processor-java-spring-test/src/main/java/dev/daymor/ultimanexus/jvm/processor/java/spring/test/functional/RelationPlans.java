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

import java.util.Set;

import org.jspecify.annotations.Nullable;

/**
 * The seed recipes of the suites that reach past their own entity to another
 * one, each {@code null} when it does not apply.
 *
 * {@snippet :
 *
 * RelationPlans relations = new RelationPlans(null, null, Set.of());
 * }
 *
 * @param  hateoasRelLink   the HATEOAS relationship-link seed recipe, or {@code null}
 * @param  childrenCreation the create-with-children recipe, or {@code null}
 * @param  distinctLeaves   the {@code relationship.field} paths whose field
 *                          the related entity varies on every row it seeds,
 *                          to satisfy a unique rule
 * @author                  Malcolm Rozé
 * @since                   0.9.0
 */
public record RelationPlans(
    @Nullable HateoasRelationshipLinkPlan hateoasRelLink, @Nullable ChildrenCreationPlan childrenCreation,
    Set<String> distinctLeaves) {

    /**
     * Defensively copies the leaf paths.
     *
     * @param hateoasRelLink   the HATEOAS relationship-link seed recipe, or {@code null}
     * @param childrenCreation the create-with-children recipe, or {@code null}
     * @param distinctLeaves   the paths whose field the related entity varies per row
     */
    public RelationPlans {

        distinctLeaves = Set.copyOf(distinctLeaves);
    }
}
