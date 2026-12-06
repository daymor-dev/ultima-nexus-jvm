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

import java.util.Objects;

/**
 * One component of a projection record paired with the JPQL
 * select expression that supplies its value.
 *
 * <p>
 * The component name is the record's canonical-constructor
 * parameter name. The select expression is rooted at the query's
 * entity alias {@code c} for entity scalars and embeddable leaves
 * ({@code c.name}, {@code c.address.city}) and at a join alias
 * named after the relationship for leaves reached one hop into a
 * singular relationship ({@code company.id}, {@code company.name});
 * {@link ProjectionDescriptor#joinRelationships()} lists those
 * relationships so the generated {@code @Query} can emit a
 * matching {@code LEFT JOIN c.company company}.
 * </p>
 *
 * {@snippet :
 *
 * ProjectionColumn id = new ProjectionColumn("id", "c.id");
 *
 * ProjectionColumn companyName = new ProjectionColumn("companyName", "company.name");
 * }
 *
 * @param  componentName    the projection record component name.
 * @param  selectExpression the JPQL path expression that yields
 *                          the component's value.
 * @author                  Malcolm Rozé
 * @since                   0.9.0
 */
public record ProjectionColumn(String componentName, String selectExpression) {

    /**
     * Canonical constructor enforcing non-null components.
     */
    public ProjectionColumn {

        Objects.requireNonNull(componentName, "componentName");
        Objects.requireNonNull(selectExpression, "selectExpression");
    }
}
