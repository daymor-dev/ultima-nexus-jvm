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
import java.util.Set;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortApplyPatchById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.MergeDtoPatchParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.PatchPayloadParser;

/**
 * Reactive Spring WebFlux controller interface for partially updating an
 * entity by its identifier under any of the three supported PATCH wire
 * formats.
 *
 * <p>
 * The reactive peer of the blocking multi-strategy PATCH controller, and it
 * shares that controller's entire parsing stack: the same
 * {@link PatchPayloadParser} façade resolves the inbound {@code Content-Type},
 * validates it against {@link #getAllowedStrategies()}, and dispatches to the
 * same RFC 7396 / RFC 6902 / partial-DTO parsers. Nothing about parsing a
 * patch is transport-specific — the façade takes a {@code byte[]} and a
 * content-type string — so the reactive stack reuses it verbatim rather than
 * carrying a parallel implementation.
 * </p>
 *
 * <p>
 * The body binds as {@code byte[]} so no message converter runs before the
 * strategy-typed parser has chosen the deserialization shape; WebFlux
 * buffers it exactly as the servlet stack does.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/items")
 * public class ItemController implements ReactiveControllerPatchById<UUID, Item, ItemDto> {
 *
 *     @Override
 *     public Set<PatchStrategy> getAllowedStrategies() {
 *
 *         return EnumSet.allOf(PatchStrategy.class);
 *     }
 *     // ... + accessors returning the façade, partial-DTO parser, input port, applier, mapper ...
 * }
 * }
 *
 * @param  <I>   The ID of type Comparable and Serializable.
 * @param  <M>   The {@link Identifiable} model.
 * @param  <OUT> The response body type.
 * @author       Malcolm Rozé
 * @see          PatchPayloadParser
 * @see          ReactiveInputPortApplyPatchById
 * @since        0.9.0
 */
public interface ReactiveControllerPatchById<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>,
    OUT> extends ReactiveConditionalWrite {

    /**
     * Returns the shared façade that resolves the inbound
     * {@code Content-Type} and dispatches to the matching parser.
     *
     * @return The façade.
     */
    PatchPayloadParser getPatchPayloadParser();

    /**
     * Returns the per-entity allow-list of accepted strategies, typically
     * derived from {@code @Patch(allowed = ...)} on the source record.
     *
     * @return The allow-list (never empty).
     */
    Set<PatchStrategy> getAllowedStrategies();

    /**
     * Returns the per-entity partial-DTO parser, or {@code null} when
     * {@link PatchStrategy#MERGE_DTO} is not allowed.
     *
     * <p>
     * This parser is per-entity because it carries the entity's DTO type; the
     * two RFC parsers are shared singletons held by the façade.
     * </p>
     *
     * @return The parser, or {@code null}.
     */
    @Nullable
    MergeDtoPatchParser<?> getMergeDtoPatchParser();

    /**
     * Returns the reactive input port that loads the target, dispatches the
     * parsed {@link Patch}, and persists the merged result.
     *
     * @return The reactive input port.
     */
    ReactiveInputPortApplyPatchById<I, M> getReactiveInputPortApplyPatchById();

    /**
     * Returns the per-entity applier that merges a parsed {@link Patch} into
     * the loaded model.
     *
     * @return The per-entity patch applier.
     */
    PatchApplier<M> getPatchApplier();

    /**
     * Returns the function mapping the merged model to the response body.
     *
     * @return The model-to-response mapping function.
     */
    Function<M, OUT> patchResponseMapper();

    /**
     * Single reactive PATCH endpoint accepting {@code application/json},
     * {@code application/merge-patch+json}, and
     * {@code application/json-patch+json}.
     *
     * @param  id                The ID of the model to partially update.
     * @param  body              The raw HTTP body, parsed per strategy.
     * @param  contentType       The inbound {@code Content-Type}, or
     *                           {@code null} — falls back to the configured
     *                           default strategy.
     * @param  ifMatch           The inbound {@code If-Match} header (RFC 9110
     *                           section 13.1.1), or {@code null}.
     * @param  ifUnmodifiedSince The inbound {@code If-Unmodified-Since}
     *                           header (RFC 9110 section 13.1.4), ignored when
     *                           {@code If-Match} is present, or {@code null}.
     * @return                   A {@link Mono} emitting {@code 200 OK} with
     *                           the merged body.
     */
    @PatchMapping(value = "/{id}", consumes = {
        MediaType.APPLICATION_JSON_VALUE, "application/merge-patch+json", "application/json-patch+json"
    })
    default Mono<ResponseEntity<OUT>> patchById(
        @PathVariable("id") final I id, @RequestBody final byte[] body,
        @RequestHeader(value = HttpHeaders.CONTENT_TYPE, required = false) @Nullable final String contentType,
        @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) @Nullable final String ifMatch,
        @RequestHeader(value = HttpHeaders.IF_UNMODIFIED_SINCE, required = false)
        @Nullable final String ifUnmodifiedSince) {

        final Patch patch
            = getPatchPayloadParser().parse(contentType, body, getAllowedStrategies(), getMergeDtoPatchParser());

        return scoped(scope -> getReactiveInputPortApplyPatchById().applyPatchById(scope, id, patch, getPatchApplier(),
            buildPrecondition(ifMatch, ifUnmodifiedSince))).next().map(patchResponseMapper()).map(WriteReplies::ok);
    }
}
