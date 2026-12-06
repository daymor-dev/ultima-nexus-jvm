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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest;

import java.io.Serializable;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortDeleteById;

/**
 * Reactive Spring WebFlux controller interface for deleting an entity by its
 * identifier.
 *
 * <p>
 * Implement this interface in a reactive {@code @RestController} to expose a
 * {@code DELETE /{id}} endpoint that delegates to the reactive delete-by-id
 * input port. The default method bridges the port's completion-only
 * {@code java.util.concurrent.Flow.Publisher} to Reactor and emits
 * {@code 204 No Content} once the delete finishes.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/items")
 * public class ItemController implements ReactiveControllerDeleteById<UUID> {
 *
 *     @Override
 *     public ReactiveInputPortDeleteById<UUID> getReactiveInputPortDeleteById() {
 *
 *         return service;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveControllerDeleteById<I extends Comparable<? super I> & Serializable>
    extends ReactiveConditionalWrite {

    /**
     * Returns the reactive input port for deleting an entity by its ID.
     *
     * @return The reactive input port.
     */
    ReactiveInputPortDeleteById<I> getReactiveInputPortDeleteById();

    /**
     * Deletes an entity by its ID reactively.
     *
     * <p>
     * A caller that names the version it read in {@code If-Match} (RFC 9110 section 13.1.1), or a date in
     * {@code If-Unmodified-Since} (section 13.1.4), deletes the row only while the stored row satisfies it: the row is
     * loaded and checked in the delete's own transaction, a stale header answers {@code 412 Precondition Failed} and
     * deletes nothing, and an id that addresses no row answers {@code 404}, exactly as on the blocking stack. When the
     * request carries both headers {@code If-Match} decides alone (section 13.2.2). A header that is not an HTTP-date
     * fails closed. A store with no read side answers {@code 501 Not Implemented} to a conditional delete. Without
     * either header the row is deleted whatever it holds.
     * </p>
     *
     * @param  id                The ID of the entity to delete.
     * @param  ifMatch           The version the caller read, or {@code null}.
     * @param  ifUnmodifiedSince The date the caller read it at, or {@code null}.
     * @return                   A {@link Mono} emitting {@code 204 No Content} once the delete completes.
     */
    @DeleteMapping("/{id}")
    default Mono<ResponseEntity<Void>> deleteById(
        @PathVariable("id") final I id,
        @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) @Nullable final String ifMatch,
        @RequestHeader(value = HttpHeaders.IF_UNMODIFIED_SINCE, required = false)
        @Nullable final String ifUnmodifiedSince) {

        return scoped(scope -> delete(scope, id, ifMatch, ifUnmodifiedSince))
            .then(Mono.fromSupplier(WriteReplies::noContent));
    }

    private Flow.Publisher<Void> delete(
        final OwnershipScope scope, final I id, @Nullable final String ifMatch,
        @Nullable final String ifUnmodifiedSince) {

        if ((ifMatch == null || ifMatch.isBlank()) && (ifUnmodifiedSince == null || ifUnmodifiedSince.isBlank())) {

            return getReactiveInputPortDeleteById().deleteById(scope, id);
        }
        return getReactiveInputPortDeleteById().deleteById(scope, id, buildPrecondition(ifMatch, ifUnmodifiedSince));
    }
}
