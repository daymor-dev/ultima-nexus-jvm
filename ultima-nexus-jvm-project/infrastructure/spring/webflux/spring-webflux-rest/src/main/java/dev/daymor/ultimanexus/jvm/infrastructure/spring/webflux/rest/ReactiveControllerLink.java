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
import java.util.function.BiFunction;
import java.util.function.Function;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortLink;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive Spring WebFlux controller interface exposing the link surface of
 * a many-to-many association as a sub-resource.
 *
 * <p>
 * This is the reactive peer of {@code MvcControllerLink} and keeps the same
 * three endpoints and the same status codes, so a client cannot tell the
 * two stacks apart:
 * </p>
 * <ul>
 * <li>{@code PUT /{targetId}} links, idempotently — re-linking an
 * already-linked pair is {@code 204}, not a conflict.</li>
 * <li>{@code DELETE /{targetId}} unlinks, idempotently — unlinking an
 * absent pair is {@code 204}.</li>
 * <li>{@code HEAD /{targetId}} answers {@code 200} when the link exists
 * and {@code 404} when it does not.</li>
 * </ul>
 *
 * <p>
 * The two identifiers arrive as path variables and are turned into the
 * owner, target and composite key by the implementor, because only the
 * generated code knows the join entity's shape.
 * </p>
 *
 * <p>
 * Each endpoint hands the input port the caller's resolved scope. A link to a
 * type that declares no ownership ignores it; when the target type is owned, the
 * generated controller resolves the scope over the target, and linking or
 * unlinking a target the caller may not change answers {@code 404} as an absent
 * one would.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/tracks/{id}/tags")
 * public class TrackTagLinkController
 *     implements ReactiveControllerLink<UUID, TrackEntity, TagEntity, TrackTagEntity, TrackTagId> {
 *
 *     @Override
 *     public ReactiveInputPortLink<TrackEntity, TagEntity, TrackTagEntity, TrackTagId> getReactiveInputPortLink() {
 *
 *         return service;
 *     }
 * }
 * }
 *
 * @param  <I> The identifier type both sides are keyed by.
 * @param  <O> The owner entity type.
 * @param  <T> The target entity type.
 * @param  <J> The join entity type, identifiable by {@code K}.
 * @param  <K> The composite-key type.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortLink
 * @since      0.9.0
 */
public interface ReactiveControllerLink<I extends Comparable<? super I> & Serializable, O extends Identifiable<?>,
    T extends Identifiable<?>, J extends Identifiable<K>, K extends Comparable<? super K> & Serializable>
    extends ReactiveRequestScope {

    /**
     * Returns the reactive input port writing the join table.
     *
     * @return The reactive input port.
     */
    ReactiveInputPortLink<O, T, J, K> getReactiveInputPortLink();

    /**
     * Returns the function building the owning side from its identifier.
     *
     * @return The owner factory.
     */
    Function<I, O> ownerOf();

    /**
     * Returns the function building the target side from its identifier.
     *
     * @return The target factory.
     */
    Function<I, T> targetOf();

    /**
     * Returns the function building the composite key from both
     * identifiers.
     *
     * @return The composite-key factory.
     */
    BiFunction<I, I, K> keyOf();

    /**
     * Returns the status answering an existence probe: {@code 200} when the
     * link is present and {@code 404} when it is not.
     *
     * @param  exists whether the link exists.
     * @return        the empty-bodied response carrying the status.
     */
    private static ResponseEntity<Void> presenceStatus(final Boolean exists) {

        if (Boolean.TRUE.equals(exists)) {

            return ResponseEntity.ok().build();
        }
        return ResponseEntity.notFound().build();
    }

    /**
     * Idempotent link endpoint.
     *
     * @param  id       The owner identifier.
     * @param  targetId The target identifier.
     * @return          A publisher emitting {@code 204 No Content}.
     */
    @PutMapping("/{targetId}")
    default
        Mono<ResponseEntity<Void>> link(@PathVariable("id") final I id, @PathVariable("targetId") final I targetId) {

        return scoped(scope -> getReactiveInputPortLink().link(scope, ownerOf().apply(id), targetOf().apply(targetId)))
            .then(Mono.fromSupplier(() -> ResponseEntity.noContent().build()));
    }

    /**
     * Idempotent unlink endpoint.
     *
     * @param  id       The owner identifier.
     * @param  targetId The target identifier.
     * @return          A publisher emitting {@code 204 No Content}.
     */
    @DeleteMapping("/{targetId}")
    default
        Mono<ResponseEntity<Void>> unlink(@PathVariable("id") final I id, @PathVariable("targetId") final I targetId) {

        return scoped(scope -> getReactiveInputPortLink().unlink(scope, keyOf().apply(id, targetId)))
            .then(Mono.fromSupplier(() -> ResponseEntity.noContent().build()));
    }

    /**
     * Existence-check endpoint, answering {@code 200} when the link is
     * present and {@code 404} when it is not.
     *
     * @param  id       The owner identifier.
     * @param  targetId The target identifier.
     * @return          A publisher emitting the status.
     */
    @RequestMapping(method = RequestMethod.HEAD, value = "/{targetId}")
    default Mono<ResponseEntity<Void>> existsLink(
        @PathVariable("id") final I id, @PathVariable("targetId") final I targetId) {

        return scoped(scope -> getReactiveInputPortLink().existsLink(scope, keyOf().apply(id, targetId))).next()
            .map(ReactiveControllerLink::presenceStatus)
            .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
