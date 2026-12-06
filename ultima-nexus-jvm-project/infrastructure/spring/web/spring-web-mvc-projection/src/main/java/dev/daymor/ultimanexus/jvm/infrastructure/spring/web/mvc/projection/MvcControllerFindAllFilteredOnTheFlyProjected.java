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

import java.io.Serializable;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedFilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring MVC controller interface that adds a
 * {@code GET /?fields=...&<filter>=...} handler returning an
 * ad-hoc projected page narrowed by a filter, sibling to the
 * unfiltered handler in {@link MvcControllerFindAllOnTheFlyProjected}.
 *
 * <p>
 * The filtered handler binds the per-entity typed
 * {@link TypedFilterRequest} record from query parameters via
 * Spring's implicit {@code @ModelAttribute} data binding, builds
 * a JPA {@link Specification} via the controller-supplied
 * {@link OnTheFlyFilterSpecBuilder} (typically a generated
 * {@code @Bean} per {@code @Queryable(filterable = true)} entity),
 * and dispatches to the resolver via the inherited
 * {@link MvcControllerOnTheFlyProjectedSupport#executeOnTheFly}
 * default method.
 * </p>
 *
 * <p>
 * The {@code F} type parameter binds the per-entity typed filter
 * record (one nullable component per {@code (property, operator)}
 * pair) — Spring binding can only populate components that exist
 * on the record, so a request for an unknown filter is structurally
 * impossible. The default method invokes
 * {@link TypedFilterRequest#toFilterRequest()} once before handing
 * the vendor-neutral request to the spec builder.
 * </p>
 *
 * <p>
 * {@code F} is the same typed filter record the regular filtered
 * surface binds: {@link TypedFilterRequest} carries no entity type,
 * so one record serves both the domain-typed listing and this
 * surface, which runs JPA Criteria queries against the persistent
 * entity, under every DTO topology.
 * </p>
 *
 * <p>
 * <strong>Codegen contract:</strong> a generated {@code {Entity}Controller}
 * implements either {@link MvcControllerFindAllOnTheFlyProjected}
 * (when {@code @Queryable(filterable = false)}) or this interface
 * with the per-entity typed filter as the {@code F} parameter
 * (when {@code filterable = true}) — never both — so Spring MVC
 * sees exactly one handler at the {@code GET /?fields=...} route
 * and no ambiguous-mapping exception is raised.
 * </p>
 *
 * @param  <F>         The typed filter-request record bound from
 *                     query parameters.
 * @param  <I_ADAPTED> The adapted ID type of the entity.
 * @param  <M>         The {@link Identifiable} source entity the
 *                     ad-hoc projection views (typically the JPA
 *                     persistent class — the Criteria-query root).
 * @author             Malcolm Rozé
 * @see                MvcControllerOnTheFlyProjectedSupport
 * @see                MvcControllerFindAllOnTheFlyProjected
 * @see                OnTheFlyFilterSpecBuilder
 * @since              0.9.0
 */
public interface MvcControllerFindAllFilteredOnTheFlyProjected<F extends TypedFilterRequest,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, M extends Identifiable<I_ADAPTED>>
    extends MvcControllerOnTheFlyProjectedSupport<I_ADAPTED, M> {

    /**
     * Returns the per-entity {@link OnTheFlyFilterSpecBuilder}
     * that translates {@link FilterRequest} into a
     * {@link Specification}.
     *
     * @return the spec builder.
     */
    OnTheFlyFilterSpecBuilder<M> getOnTheFlyFilterSpecBuilder();

    /**
     * Loads an ad-hoc projected page narrowed by the bound
     * filter for the request-supplied {@link FieldsParam} and
     * {@link FindAllQuery}.
     *
     * @param  filter The typed filter record bound from query
     *                parameters via Spring's implicit
     *                {@code @ModelAttribute} data binding.
     * @param  fields The parsed {@code ?fields=} parameter.
     * @param  query  The page request, ordering, and filter
     *                carrier.
     * @return        A {@link ResponseEntity} carrying a {@link
     *                dev.daymor.ultimanexus.jvm.application.contract.pagination.Page}
     *                of {@link java.util.Map} rows.
     */
    @GetMapping(value = {
        "", "/"
    }, params = "fields")
    default ResponseEntity<?> findAllFilteredOnTheFlyProjected(
        @ModelAttribute final F filter, final FieldsParam fields, final FindAllQuery<M> query) {

        final Specification<M> spec = getOnTheFlyFilterSpecBuilder().build(filter.toFilterRequest(), query.order());
        return ResponseEntity.ok(executeOnTheFly(fields, spec, query));
    }
}
