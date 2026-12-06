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

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring MVC controller interface that adds a
 * {@code GET /?fields=...} handler returning an ad-hoc projected
 * page, sibling to the regular {@code
 * dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.pagination.MvcControllerFindAll
 * MvcControllerFindAll} on the same path.
 *
 * <p>
 * The handler is annotated
 * {@code @GetMapping(value = {"", "/"}, params = "fields")} so
 * Spring MVC routes requests carrying {@code ?fields=} to this
 * handler and routes the unparameterised case to the regular
 * {@code findAll}. Inherits the per-entity wiring + the
 * {@code resolveFields} / {@code executeOnTheFly} helpers from
 * {@link MvcControllerOnTheFlyProjectedSupport}.
 * </p>
 *
 * <p>
 * Generated controllers add this interface as a superinterface
 * automatically when their entity declares
 * {@code @Queryable(filterable = false)}; controllers for
 * {@code filterable = true} entities implement
 * {@link MvcControllerFindAllFilteredOnTheFlyProjected} instead so
 * Spring MVC sees exactly one on-the-fly handler at the route.
 * </p>
 *
 * @param  <I_ADAPTED> The adapted ID type of the entity.
 * @param  <M>         The {@link Identifiable} source entity the
 *                     ad-hoc projection views.
 * @author             Malcolm Rozé
 * @see                MvcControllerOnTheFlyProjectedSupport
 * @see                MvcControllerFindAllFilteredOnTheFlyProjected
 * @since              0.9.0
 */
public interface MvcControllerFindAllOnTheFlyProjected<I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable,
    M extends Identifiable<I_ADAPTED>> extends MvcControllerOnTheFlyProjectedSupport<I_ADAPTED, M> {

    /**
     * Loads an ad-hoc projected page for the request-supplied
     * {@link FieldsParam} and {@link FindAllQuery}.
     *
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
    default ResponseEntity<?> findAllOnTheFlyProjected(final FieldsParam fields, final FindAllQuery<M> query) {

        return ResponseEntity.ok(executeOnTheFly(fields, null, query));
    }
}
