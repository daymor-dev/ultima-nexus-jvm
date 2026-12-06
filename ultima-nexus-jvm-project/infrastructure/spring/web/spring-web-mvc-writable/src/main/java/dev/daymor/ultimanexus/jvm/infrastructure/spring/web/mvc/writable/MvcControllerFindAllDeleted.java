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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.writable;

import java.io.Serializable;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;

import dev.daymor.ultimanexus.jvm.adapter.input.writable.InputAdapterFindAllDeleted;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring MVC controller interface for listing the soft-deleted entities.
 *
 * <p>
 * Implement this interface in a {@code @RestController} to expose a
 * {@code GET /deleted} endpoint that returns the entity's trash — the rows
 * a soft-delete has hidden from every ordinary query, each addressable for
 * restore through {@link MvcControllerRestoreById}. The endpoint delegates
 * to an {@link InputAdapterFindAllDeleted}, which maps the deleted models
 * into the outbound response type.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/drafts")
 * public class MyController implements MvcControllerFindAllDeleted<UUID, Draft> {
 *
 *     private final InputAdapterFindAllDeleted<UUID, Draft, ResponseEntity<?>> adapter;
 *
 *     @Override
 *     public InputAdapterFindAllDeleted<UUID, Draft, ResponseEntity<?>> getInputAdapterFindAllDeleted() {
 *
 *         return adapter;
 *     }
 * }
 * }
 *
 * @param  <I_ADAPTED> The adapted ID of type Comparable and Serializable.
 * @param  <M>         The {@link Identifiable} model.
 * @author             Malcolm Rozé
 * @see                MvcControllerRestoreById
 * @since              0.9.0
 */
public interface MvcControllerFindAllDeleted<I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable,
    M extends Identifiable<I_ADAPTED>> {

    /**
     * Returns the input adapter used to list the soft-deleted entities.
     *
     * @return The input adapter.
     */
    InputAdapterFindAllDeleted<I_ADAPTED, M, ResponseEntity<?>> getInputAdapterFindAllDeleted();

    /**
     * Lists the soft-deleted entities.
     *
     * @return A {@link ResponseEntity} carrying the soft-deleted rows.
     */
    @GetMapping("/deleted")
    default ResponseEntity<?> findAllDeleted() {

        return getInputAdapterFindAllDeleted().findAllDeleted();
    }
}
