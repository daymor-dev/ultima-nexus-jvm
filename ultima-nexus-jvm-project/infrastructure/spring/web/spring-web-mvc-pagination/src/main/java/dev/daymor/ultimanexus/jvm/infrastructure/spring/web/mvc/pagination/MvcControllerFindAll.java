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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.pagination;

import java.io.Serializable;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;

import dev.daymor.ultimanexus.jvm.adapter.input.pagination.InputAdapterFindAll;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring MVC controller interface for retrieving a page of
 * entities.
 *
 * <p>
 * Implement this interface in a {@code @RestController} to expose
 * a {@code GET /} endpoint that delegates to an
 * {@link InputAdapterFindAll} for the paginated query. The
 * {@link FindAllQuery} parameter is expected to be bound from
 * {@code ?page=&size=&sort=} query parameters by a
 * {@code PageRequestArgumentResolver} registered from the
 * companion {@code spring-web-pagination} module.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/companies")
 * public class CompanyController implements MvcControllerFindAll<UUID, Company> {
 *
 *     private final InputAdapterFindAll<FindAllQuery<Company>, UUID, Company, ResponseEntity<?>> adapter;
 *
 *     @Override
 *     public InputAdapterFindAll<FindAllQuery<Company>, UUID, Company, ResponseEntity<?>> getInputAdapterFindAll() {
 *
 *         return adapter;
 *     }
 * }
 * }
 *
 * @param  <I_ADAPTED> The adapted ID of type Comparable and
 *                     Serializable.
 * @param  <M>         The {@link Identifiable} model.
 * @author             Malcolm Rozé
 * @see                InputAdapterFindAll
 * @since              0.9.0
 */
public interface MvcControllerFindAll<I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable,
    M extends Identifiable<I_ADAPTED>> {

    /**
     * Returns the input adapter used to retrieve a page of
     * entities.
     *
     * @return The input adapter.
     */
    InputAdapterFindAll<FindAllQuery<M>, I_ADAPTED, M, ResponseEntity<?>> getInputAdapterFindAll();

    /**
     * Retrieves a page of entities matching the bound query.
     *
     * @param  query The inbound {@link FindAllQuery} bound by the
     *               framework's argument resolver from
     *               {@code ?page=&size=&sort=} query parameters.
     * @return       A {@link ResponseEntity} containing the
     *               page.
     */
    @GetMapping({
        "", "/"
    })
    default ResponseEntity<?> findAll(final FindAllQuery<M> query) {

        return getInputAdapterFindAll().findAll(query);
    }
}
