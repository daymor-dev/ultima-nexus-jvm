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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.projection;

import org.springframework.data.jpa.domain.Specification;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;

/**
 * Per-entity seam the on-the-fly {@code ?fields=} filtered handler
 * uses to translate a {@link FilterRequest} into a JPA
 * {@link Specification} for the on-the-fly resolver.
 *
 * <p>
 * Decouples the MVC layer from {@code spring-data-filter} —
 * implementations live next to the entity (typically as a
 * code-generated {@code @Bean}) and call into
 * {@code FilterSpecificationBuilder} themselves.
 * </p>
 *
 * <p>
 * The codegen weave for {@code @Queryable(filterable = true)}
 * entities emits one {@code @Bean} returning an instance
 * parameterised on the entity's adapted type, alongside the
 * existing {@code ProjectionLeafRegistryHolder} bean.
 * </p>
 *
 * @param  <M> The entity type the spec is built for.
 * @author     Malcolm Rozé
 * @see        MvcControllerFindAllFilteredOnTheFlyProjected
 * @since      0.9.0
 */
@FunctionalInterface
public interface OnTheFlyFilterSpecBuilder<M> {

    /**
     * Builds a {@link Specification} from the request-driven
     * filter and the order context.
     *
     * @param  filter The framework filter request (never
     *                {@code null}; pass {@link
     *                FilterRequest#empty()} for "no filter").
     * @param  order  The pagination order context — passed through
     *                so implementations may add order-aware
     *                predicates (e.g. cursor keyset bounds), even
     *                though the default impl uses only
     *                {@code filter} and the entity's customSpec /
     *                inverse-registry.
     * @return        The composed specification.
     */
    Specification<M> build(FilterRequest filter, Order<M> order);
}
