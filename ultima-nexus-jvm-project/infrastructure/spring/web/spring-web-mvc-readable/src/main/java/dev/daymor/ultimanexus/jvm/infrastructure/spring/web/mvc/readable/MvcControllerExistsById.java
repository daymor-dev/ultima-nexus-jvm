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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.readable;

import java.io.Serializable;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

import dev.daymor.ultimanexus.jvm.adapter.input.readable.InputAdapterExistsById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring MVC controller interface for checking entity existence by
 * identifier via HTTP {@code HEAD}.
 *
 * <p>
 * Implement this interface in a {@code @RestController} to expose a
 * {@code HEAD /{id}} endpoint that delegates to an
 * {@link InputAdapterExistsById} for existence verification. Using
 * {@code HEAD} instead of {@code GET} is more RESTful and avoids
 * the overhead of fetching and serializing the full entity &mdash;
 * the underlying {@code existsById} query only checks for the
 * presence of the row.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/companies")
 * public class CompanyController implements MvcControllerExistsById<UUID, Long, Company> {
 *
 *     private final InputAdapterExistsById<UUID, Long, ResponseEntity<?>> adapter;
 *
 *     @Override
 *     public InputAdapterExistsById<UUID, Long, ResponseEntity<?>> getInputAdapterExistsById() {
 *
 *         return adapter;
 *     }
 * }
 * }
 *
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and Serializable.
 * @param  <M>         The {@link Identifiable} model.
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
public interface MvcControllerExistsById<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, M extends Identifiable<I_ADAPTED>> {

    /**
     * Returns the input adapter to verify the existence by ID.
     *
     * @return The input adapter to verify the existence by ID.
     */
    InputAdapterExistsById<I, I_ADAPTED, ResponseEntity<?>> getInputAdapterExistsById();

    /**
     * Verifies if the model exists by ID using HTTP {@code HEAD}.
     *
     * <p>
     * This overrides Spring MVC's auto-generated {@code HEAD}
     * handler (which delegates to the {@code GET} handler and
     * strips the body) with an optimized path that uses
     * {@code existsById} instead of {@code findById}.
     * </p>
     *
     * @param  id The ID of the model to verify the existence.
     * @return    A {@link ResponseEntity} containing the result
     *            of the verification.
     */
    @RequestMapping(value = "/{id}", method = RequestMethod.HEAD)
    default ResponseEntity<?> existsById(@PathVariable("id") final I id) {

        return getInputAdapterExistsById().existsById(id);
    }
}
