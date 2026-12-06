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

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import dev.daymor.ultimanexus.jvm.adapter.input.readable.InputAdapterFindByBusinessKey;

/**
 * Spring MVC controller interface for finding an entity by its business
 * key.
 *
 * <p>
 * Implement this interface in a {@code @RestController} to expose a
 * {@code GET /by-business-key/{value}} endpoint that delegates to an
 * {@link InputAdapterFindByBusinessKey}, the inverse-of-id sibling of
 * {@link MvcControllerFindById}. A business key is unique, so the lookup
 * returns the single matching resource (or {@code 404 Not Found}) rather
 * than a page — distinct from filtering, and backed by Hibernate's
 * natural-id cache.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/payments")
 * public class MyController implements MvcControllerFindByBusinessKey<String, Payment> {
 *
 *     private final InputAdapterFindByBusinessKey<String, Payment, ResponseEntity<?>> adapter;
 *
 *     @Override
 *     public InputAdapterFindByBusinessKey<String, Payment, ResponseEntity<?>> getInputAdapterFindByBusinessKey() {
 *
 *         return adapter;
 *     }
 * }
 * }
 *
 * @param  <K> The business-key value type.
 * @param  <M> The model type.
 * @author     Malcolm Rozé
 * @see        MvcControllerFindById
 * @since      0.9.0
 */
public interface MvcControllerFindByBusinessKey<K, M> {

    /**
     * Returns the input adapter to find by business key.
     *
     * @return The input adapter to find by business key.
     */
    InputAdapterFindByBusinessKey<K, M, ResponseEntity<?>> getInputAdapterFindByBusinessKey();

    /**
     * Finds a model by its business key.
     *
     * @param  businessKey The business-key value from the path.
     * @return             A {@link ResponseEntity} carrying the matching
     *                     resource, or {@code 404 Not Found}.
     */
    @GetMapping("/by-business-key/{value}")
    default ResponseEntity<?> findByBusinessKey(@PathVariable("value") final K businessKey) {

        return getInputAdapterFindByBusinessKey().findByBusinessKey(businessKey);
    }
}
