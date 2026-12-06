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
import java.time.Instant;
import java.util.concurrent.Flow;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionFailedException;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.adapter.ConditionalRequestSupport;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.adapter.WritePreconditions;

/**
 * Reactive Spring WebFlux controller interface for replacing an entity by
 * its identifier.
 *
 * <p>
 * Implement this interface in a reactive {@code @RestController} to expose a
 * {@code PUT /{id}} endpoint that maps the validated request body to a model
 * through {@link #updateRequestMapper()}, delegates to the reactive
 * update-by-id input port, maps the updated model through
 * {@link #updateResponseMapper()}, and emits {@code 200 OK} with the body —
 * or {@code 404 Not Found} when the port completes empty.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/items")
 * public class ItemController implements ReactiveControllerUpdateById<UUID, ItemDto, Item, ItemDto> {
 *
 *     @Override
 *     public ReactiveInputPortUpdateById<UUID, Item> getReactiveInputPortUpdateById() {
 *
 *         return service;
 *     }
 *
 *     @Override
 *     public Function<ItemDto, Item> updateRequestMapper() {
 *
 *         return mapper::toModel;
 *     }
 *
 *     @Override
 *     public Function<Item, ItemDto> updateResponseMapper() {
 *
 *         return mapper::toDto;
 *     }
 * }
 * }
 *
 * @param  <I>   The ID of type Comparable and Serializable.
 * @param  <IN>  The request body type.
 * @param  <M>   The {@link Identifiable} model.
 * @param  <OUT> The response body type.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
public interface ReactiveControllerUpdateById<I extends Comparable<? super I> & Serializable, IN,
    M extends Identifiable<I>, OUT> extends ReactiveRequestScope {

    /**
     * Returns the reactive input port for updating an entity by its ID.
     *
     * @return The reactive input port.
     */
    ReactiveInputPortUpdateById<I, M> getReactiveInputPortUpdateById();

    /**
     * Returns the function mapping the request body to a model.
     *
     * @return The request-to-model mapping function.
     */
    Function<IN, M> updateRequestMapper();

    /**
     * Returns the function mapping the updated model to the response body.
     *
     * @return The model-to-response mapping function.
     */
    Function<M, OUT> updateResponseMapper();

    /**
     * Returns the optimistic-lock version the stored model carries, which is published as the {@code ETag} of the
     * written model.
     *
     * <p>
     * The default returns {@code null}: a model with no version has nothing to name. The generated controller of a
     * {@code versioned = true} entity overrides it with the entity's version.
     * </p>
     *
     * @param  model The written model.
     * @return       The version, or {@code null} when the model has none.
     */
    default @Nullable Long writtenVersionOf(final M model) {

        return null;
    }

    /**
     * Returns the instant the stored model was last modified, which is published as the {@code Last-Modified} of the
     * written model.
     *
     * <p>
     * The default returns {@code null}: a model that records no modification has nothing to name. The generated
     * controller of an {@code auditable = true} entity overrides it with the entity's last-modification instant, the
     * one the write stamped.
     * </p>
     *
     * @param  model The written model.
     * @return       The last-modification instant, or {@code null} when the model has none.
     */
    default @Nullable Instant writtenLastModifiedOf(final M model) {

        return null;
    }

    /**
     * Returns the model to write when the caller read it at a given version.
     *
     * <p>
     * The default returns the model unchanged: a model with no version cannot be written conditionally. The
     * generated controller of a {@code versioned = true} entity overrides it so the write changes the row only while
     * the row still holds that version.
     * </p>
     *
     * @param  model   The model mapped from the request body.
     * @param  version The version the caller named in {@code If-Match}.
     * @return         The model carrying the version to check.
     */
    default M withExpectedVersion(final M model, final long version) {

        return model;
    }

    /**
     * Replaces an entity by its ID reactively.
     *
     * <p>
     * A caller that names the version it read in {@code If-Match} changes the row only while the row still holds
     * it; a write that lost the race answers {@code 412 Precondition Failed}. Without {@code If-Match} the write
     * replaces whatever the row holds.
     * </p>
     *
     * <p>
     * A caller that names a date in {@code If-Unmodified-Since} (RFC 9110 section 13.1.4) changes the row only while
     * its last-modified instant is not later than that date; the stored row is loaded and checked in the write's own
     * transaction, and a stale date answers {@code 412 Precondition Failed}, exactly as on the blocking stack and on
     * PATCH. A header that is not an HTTP-date fails closed. When the request also carries {@code If-Match}, the date
     * is ignored (RFC 9110 sections 13.1.4 and 13.2.2): the version decides alone.
     * </p>
     *
     * @param  id                The ID of the entity to replace; it is authoritative, so a body that omits its own id
     *                           replaces the addressed entity and a body that carries another id answers
     *                           {@code 400 Bad Request} once the row is known to the caller: a row the caller cannot
     *                           reach answers {@code 404} whatever the body carries.
     * @param  object            The validated replacement body.
     * @param  ifMatch           The version the caller read (RFC 7232 section 3.1), or {@code null}.
     * @param  ifUnmodifiedSince The date the caller read it at (RFC 9110 section 13.1.4), or {@code null}.
     * @return                   A {@link Mono} emitting {@code 200 OK} with the updated body, the {@code ETag} of a
     *                           versioned
     *                           model and the {@code Last-Modified} of an audited one, or {@code 404 Not Found} when
     *                           absent.
     */
    // Spring's @Validated, not Jakarta's @Valid: the body is a type variable, which Hibernate Validator
    // flags as a potential container (HV000272); Spring's request-body resolver honours either.
    @PutMapping("/{id}")
    default Mono<ResponseEntity<OUT>> updateById(
        @PathVariable("id") final I id, @Validated @RequestBody final IN object,
        @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) @Nullable final String ifMatch,
        @RequestHeader(value = HttpHeaders.IF_UNMODIFIED_SINCE, required = false)
        @Nullable final String ifUnmodifiedSince) {

        final Long expected = ConditionalRequestSupport.expectedVersion(ifMatch);
        final M mapped = updateRequestMapper().apply(object);

        final M model;

        if (expected == null) {

            model = mapped;
        } else {

            model = withExpectedVersion(mapped, expected);
        }

        final String date = WritePreconditions.ifUnmodifiedSinceFor(ifMatch, ifUnmodifiedSince);

        return scoped(scope -> write(scope, id, model, date)).next()
            .onErrorMap(OptimisticLockingFailureException.class, stale -> staleWrite(expected, stale))
            .map(written -> ConditionalRequestSupport.okWithNoStore(updateResponseMapper().apply(written),
                writtenVersionOf(written), writtenLastModifiedOf(written)))
            .defaultIfEmpty(ResponseEntity.notFound().build());
    }

    private Flow.Publisher<M> write(
        final OwnershipScope scope, final I id, final M model, @Nullable final String ifUnmodifiedSince) {

        if (ifUnmodifiedSince == null || ifUnmodifiedSince.isBlank()) {

            return getReactiveInputPortUpdateById().updateById(scope, id, model);
        }
        return getReactiveInputPortUpdateById().updateById(scope, id, model, snapshot -> ConditionalRequestSupport
            .ifUnmodifiedSincePasses(ifUnmodifiedSince, snapshot.lastModifiedAt()));
    }

    private static Throwable staleWrite(@Nullable final Long expected, final OptimisticLockingFailureException stale) {

        if (expected == null) {

            return stale;
        }

        return new PreconditionFailedException(
            "The resource is no longer at version " + expected + "; read it again before writing", stale);
    }
}
