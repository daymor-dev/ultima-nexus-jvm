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
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

import dev.daymor.ultimanexus.jvm.adapter.input.writable.InputAdapterDeleteById;
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring MVC controller interface for deleting an entity by its
 * identifier.
 *
 * <p>
 * Implement this interface in a {@code @RestController} to expose a
 * {@code DELETE /{id}} endpoint that delegates to an
 * {@link InputAdapterDeleteById} for entity deletion.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/items")
 * public class MyController implements MvcControllerDeleteById<UUID, Long, Dto, Item> {
 *
 *     private final InputAdapterDeleteById<UUID, Long, Item, ResponseEntity<?>> adapter;
 *
 *     @Override
 *     public InputAdapterDeleteById<UUID, Long, Item, ResponseEntity<?>> getInputAdapterDeleteById() {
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
public interface MvcControllerDeleteById<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, IN, M extends Identifiable<I_ADAPTED>> {

    /**
     * Returns the input adapter to delete by ID.
     *
     * @return The input adapter to delete by ID.
     */
    InputAdapterDeleteById<I, I_ADAPTED, M, ResponseEntity<?>> getInputAdapterDeleteById();

    /**
     * Builds the conditional-request precondition predicate from
     * inbound {@code If-Match} / {@code If-Unmodified-Since} headers.
     * The default implementation returns an always-{@code true}
     * predicate; controllers for entities that want RFC 7232
     * conditional deletes override this hook to compare the loaded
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
     *                           transaction as the delete.
     */
    default Predicate<VersionSnapshot> buildPrecondition(
        @Nullable final String ifMatch, @Nullable final String ifUnmodifiedSince) {

        return model -> true;
    }

    /**
     * Deletes a model by ID.
     *
     * @param  id                The ID of the model to delete.
     * @param  ifMatch           The inbound {@code If-Match} header
     *                           (RFC 7232 §3.1) — may be absent.
     * @param  ifUnmodifiedSince The inbound {@code If-Unmodified-Since}
     *                           header (RFC 7232 §3.4) — may be absent.
     * @return                   A {@link ResponseEntity} containing the
     *                           result of the deletion.
     */
    @DeleteMapping("/{id}")
    default ResponseEntity<?> deleteById(
        @PathVariable("id") final I id,
        @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) @Nullable final String ifMatch,
        @RequestHeader(value = HttpHeaders.IF_UNMODIFIED_SINCE, required = false)
        @Nullable final String ifUnmodifiedSince) {

        return getInputAdapterDeleteById().deleteById(id, buildPrecondition(ifMatch, ifUnmodifiedSince));
    }
}
