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

import dev.daymor.ultimanexus.jvm.adapter.input.filter.InputAdapterCountFiltered;
import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedFilterRequest;

/**
 * Spring MVC controller interface for counting entities matching
 * a typed {@link TypedFilterRequest} record via HTTP
 * {@code GET /count}.
 *
 * <p>
 * Implement this interface in a {@code @RestController} to expose
 * a {@code GET /count} endpoint that accepts the same typed
 * filter parameters as the paginated find endpoint and delegates
 * to an {@link InputAdapterCountFiltered}. The {@code F} type
 * parameter binds the per-entity typed filter record (one
 * nullable component per {@code (property, operator)} pair),
 * populated from query parameters by Spring's implicit
 * {@code @ModelAttribute} data binding.
 * </p>
 *
 * <p>
 * The typed record IS the allowlist: Spring binding can only
 * populate components that exist on the record, so a request
 * for an unknown filter is structurally impossible. A request
 * with no filter parameters binds an empty record and returns
 * the total row count, so the same handler covers both
 * {@code GET /count} and {@code GET /count?...filter...} cases.
 * </p>
 *
 * <p>
 * <strong>Architectural note:</strong> this interface intentionally
 * does NOT extend an unfiltered count interface. Inheriting two
 * default {@code @GetMapping("/count")} methods from a parent and
 * a child interface would trigger a Spring MVC {@code Ambiguous
 * mapping} error at startup. The empty-filter case is handled
 * directly by the filtered endpoint, so an unfiltered interface
 * is not needed.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/companies")
 * public class CompanyController implements MvcControllerCountFiltered<CompanyFilterRequest, UUID> {
 *
 *     private final InputAdapterCountFiltered<CompanyFilterRequest, UUID, ResponseEntity<?>> adapter;
 *
 *     @Override
 *     public InputAdapterCountFiltered<CompanyFilterRequest, UUID, ResponseEntity<?>> getInputAdapterCountFiltered() {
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
 * @author             Malcolm Rozé
 * @see                InputAdapterCountFiltered
 * @see                TypedFilterRequest
 * @since              0.9.0
 */
public interface MvcControllerCountFiltered<F extends TypedFilterRequest,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable> {

    /**
     * Returns the input adapter used to retrieve the filtered
     * row count.
     *
     * @return The input adapter.
     */
    InputAdapterCountFiltered<F, I_ADAPTED, ResponseEntity<?>> getInputAdapterCountFiltered();

    /**
     * Counts entities matching the bound typed filter record.
     *
     * @param  filter The typed filter record bound from query
     *                parameters via Spring's implicit
     *                {@code @ModelAttribute} data binding.
     * @return        A {@link ResponseEntity} containing the
     *                matching row count.
     */
    @GetMapping("/count")
    default ResponseEntity<?> countFiltered(@ModelAttribute final F filter) {

        return getInputAdapterCountFiltered().countFiltered(filter);
    }
}
