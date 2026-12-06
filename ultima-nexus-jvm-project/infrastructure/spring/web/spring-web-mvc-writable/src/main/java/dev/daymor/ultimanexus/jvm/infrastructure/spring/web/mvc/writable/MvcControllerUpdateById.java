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
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import dev.daymor.ultimanexus.jvm.adapter.input.writable.InputAdapterUpdateById;
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring MVC controller interface for fully updating an entity by its
 * identifier.
 *
 * <p>
 * Implement this interface in a {@code @RestController} to expose a
 * {@code PUT /{id}} endpoint that delegates to an
 * {@link InputAdapterUpdateById} for entity update.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/items")
 * public class MyController implements MvcControllerUpdateById<UUID, Long, Dto, Item> {
 *
 *     private final InputAdapterUpdateById<UUID, Long, Dto, Item, ResponseEntity<?>> adapter;
 *
 *     @Override
 *     public InputAdapterUpdateById//
 *     <UUID, Long, Dto, Item, ResponseEntity<?>> //
 *         getInputAdapterUpdateById() {
 *
 *         return adapter;
 *     }
 * }
 * }
 *
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and Serializable.
 * @param  <IN>        The input type.
 * @param  <M>         The {@link Identifiable} model.
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
public interface MvcControllerUpdateById<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, IN, M extends Identifiable<I_ADAPTED>> {

    /**
     * Returns the input adapter to update by ID.
     *
     * @return The input adapter to update by ID.
     */
    InputAdapterUpdateById<I, I_ADAPTED, IN, M, ResponseEntity<?>> getInputAdapterUpdateById();

    /**
     * Builds the conditional-request precondition predicate from
     * inbound {@code If-Match} / {@code If-Unmodified-Since} headers.
     * The default implementation returns an always-{@code true}
     * predicate; controllers for entities that want RFC 7232
     * conditional updates override this hook to compare the loaded
     * entity's {@code @Version} or last-modified timestamp against
     * the supplied bounds.
     *
     * @param  ifMatch           The raw {@code If-Match} header value,
     *                           or {@code null} when absent.
     * @param  ifUnmodifiedSince The raw {@code If-Unmodified-Since}
     *                           header value, or {@code null} when
     *                           absent.
     * @return                   A predicate evaluated against the
     *                           loaded entity inside the same
     *                           transaction as the update.
     */
    default Predicate<VersionSnapshot> buildPrecondition(
        @Nullable final String ifMatch, @Nullable final String ifUnmodifiedSince) {

        return model -> true;
    }

    /**
     * Updates a model by ID.
     *
     * @param  id                The ID of the model to update.
     * @param  object            The object to update.
     * @param  ifMatch           The inbound {@code If-Match} header
     *                           (RFC 7232 §3.1) — may be absent.
     * @param  ifUnmodifiedSince The inbound {@code If-Unmodified-Since}
     *                           header (RFC 7232 §3.4) — may be absent.
     * @return                   A {@link ResponseEntity} containing the
     *                           result of the update.
     */
    // Spring's @Validated, not Jakarta's @Valid: the body is a type variable, which Hibernate Validator
    // flags as a potential container (HV000272); Spring's request-body resolver honours either.
    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    default ResponseEntity<?> updateById(
        @PathVariable("id") final I id, @Validated @RequestBody final IN object,
        @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) @Nullable final String ifMatch,
        @RequestHeader(value = HttpHeaders.IF_UNMODIFIED_SINCE, required = false)
        @Nullable final String ifUnmodifiedSince) {

        return getInputAdapterUpdateById().updateById(id, object, buildPrecondition(ifMatch, ifUnmodifiedSince));
    }
}
