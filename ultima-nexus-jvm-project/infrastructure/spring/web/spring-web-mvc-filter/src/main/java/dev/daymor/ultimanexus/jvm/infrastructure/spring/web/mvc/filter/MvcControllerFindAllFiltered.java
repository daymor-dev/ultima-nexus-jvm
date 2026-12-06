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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.filter;

import java.io.Serializable;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;

import dev.daymor.ultimanexus.jvm.adapter.input.filter.InputAdapterFindAllFiltered;
import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedFilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring MVC controller interface for retrieving a filtered
 * page of entities via a typed
 * {@link TypedFilterRequest} record.
 *
 * <p>
 * Implement this interface in a {@code @RestController} to expose
 * a {@code GET /} endpoint that delegates to an
 * {@link InputAdapterFindAllFiltered} for the filtered query.
 * The {@code F} type parameter binds the per-entity typed filter
 * record (one nullable component per {@code (property, operator)}
 * pair), populated from query parameters by Spring's implicit
 * {@code @ModelAttribute} data binding. The {@link FindAllQuery}
 * carrying the {@code PageRequest} and {@code Order} is bound by
 * the framework's {@code PageRequestArgumentResolver} from
 * {@code ?page=&size=&sort=&total=&cursor=&after=&before=} query
 * parameters.
 * </p>
 *
 * <p>
 * The typed record IS the allowlist: Spring binding can only
 * populate components that exist on the record, so a request for
 * an unknown filter is structurally impossible. There is no
 * runtime field-and-operator validation.
 * </p>
 *
 * <p>
 * The single-{@link FindAllQuery} parameter shape (instead of
 * separate {@code PageRequest} + {@code Order} parameters) is what
 * lets Spring Data Commons' {@code ProxyingHandlerMethodArgumentResolver}
 * stay out of the way: when only the typed-record + a concrete
 * non-interface placeholder are visible, the projecting resolver
 * skips this method entirely and the framework's
 * {@code PageRequestArgumentResolver} resolves the
 * {@link FindAllQuery} from query parameters.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/companies")
 * public class CompanyController implements MvcControllerFindAllFiltered<CompanyFilterRequest, UUID, CompanyEntity> {
 *
 *     private final InputAdapterFindAllFiltered<CompanyFilterRequest, UUID, CompanyEntity, ResponseEntity<?>> adapter;
 *
 *     @Override
 *     public
 *         InputAdapterFindAllFiltered<CompanyFilterRequest, UUID, CompanyEntity, ResponseEntity<?>>
 *         getInputAdapterFindAllFiltered() {
 *
 *         return adapter;
 *     }
 * }
 * }
 *
 * @param  <F>         The typed filter-request record bound from
 *                     query parameters.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and
 *                     Serializable.
 * @param  <M>         The {@link Identifiable} model.
 * @author             Malcolm Rozé
 * @see                InputAdapterFindAllFiltered
 * @see                TypedFilterRequest
 * @see                FindAllQuery
 * @since              0.9.0
 */
public interface MvcControllerFindAllFiltered<F extends TypedFilterRequest,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, M extends Identifiable<I_ADAPTED>> {

    /**
     * Returns the input adapter used to retrieve a filtered page
     * of entities.
     *
     * @return The input adapter.
     */
    InputAdapterFindAllFiltered<F, I_ADAPTED, M, ResponseEntity<?>> getInputAdapterFindAllFiltered();

    /**
     * Retrieves a filtered page of entities matching the bound
     * typed filter and pagination query.
     *
     * @param  filter The typed filter record bound from query
     *                parameters via Spring's implicit
     *                {@code @ModelAttribute} data binding.
     * @param  query  The combined page request + ordering bound
     *                from {@code ?page=&size=&sort=&total=&cursor=&after=&before=}
     *                query parameters by the framework's
     *                {@code PageRequestArgumentResolver}.
     * @return        A {@link ResponseEntity} containing the
     *                filtered page.
     */
    @GetMapping({
        "", "/"
    })
    default ResponseEntity<?> findAllFiltered(@ModelAttribute final F filter, final FindAllQuery<M> query) {

        return getInputAdapterFindAllFiltered().findAllFiltered(filter, query);
    }
}
