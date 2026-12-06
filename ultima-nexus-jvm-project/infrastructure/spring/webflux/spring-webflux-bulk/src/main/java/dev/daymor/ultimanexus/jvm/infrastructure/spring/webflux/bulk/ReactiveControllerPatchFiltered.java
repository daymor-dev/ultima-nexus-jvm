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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.bulk;

import java.io.Serializable;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseShaper;
import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedFilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortPatchFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkControllerSupport;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkPreferHeaderParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkQueryParams;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkRequestContext;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.MergeDtoPatchParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.PatchPayloadParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest.ReactiveRequestScope;

/**
 * Spring WebFlux controller interface for the predicate-driven {@code PATCH_FILTERED} endpoint -
 * {@code PATCH /entities?<filter>}.
 *
 * <p>
 * The reactive peer of the blocking {@code MvcControllerPatchFiltered}, with the same wire contract: one patch
 * document (merge patch, JSON patch or the partial DTO) is applied to every row the typed filter matches, and
 * the response is the aggregate {@code BulkResult} with the number of rows patched.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/items")
 * public class ItemController implements ReactiveControllerPatchFiltered<ItemFilterRequest, UUID, Item> {
 *
 *     // accessors returning the service, the patch parser and applier and the bulk collaborators ...
 * }
 * }
 *
 * @param  <F> The typed filter request bound from the query string.
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortPatchFiltered
 * @since      0.9.0
 */
public interface ReactiveControllerPatchFiltered<F extends TypedFilterRequest,
    I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends BulkControllerSupport, ReactiveRequestScope {

    /**
     * Returns the parser that turns a body and its content type into a patch.
     *
     * @return The patch payload parser.
     */
    PatchPayloadParser getPatchPayloadParser();

    /**
     * Returns the patch strategies the entity accepts.
     *
     * @return The allowed strategies.
     */
    Set<PatchStrategy> getAllowedStrategies();

    /**
     * Returns the partial-DTO parser, or {@code null} when the entity does not accept that format.
     *
     * @return The merge-DTO parser or {@code null}.
     */
    @Nullable
    MergeDtoPatchParser<?> getMergeDtoPatchParser();

    /**
     * Returns the input port that runs the filtered patch.
     *
     * @return The reactive input port (never {@code null}).
     */
    ReactiveInputPortPatchFiltered<I, M> getReactiveInputPortPatchFiltered();

    /**
     * Returns the entity's patch applier.
     *
     * @return The patch applier.
     */
    PatchApplier<M> getPatchApplier();

    /**
     * {@code PATCH} endpoint applying one patch document to every row the filter matches.
     *
     * @param  filter        The typed filter request.
     * @param  body          The raw patch document.
     * @param  contentType   The request content type, or {@code null} when absent.
     * @param  preferHeaders The raw {@code Prefer:} header values, or {@code null} when absent.
     * @param  queryParams   The bound bulk query parameters.
     * @return               A {@link ResponseEntity} carrying the encoded aggregate {@code BulkResult}.
     */
    @PatchMapping(value = {
        "", "/"
    }, consumes = {
        MediaType.APPLICATION_JSON_VALUE, "application/merge-patch+json", "application/json-patch+json"
    })
    default Mono<ResponseEntity<?>> patchAllFiltered(
        @ModelAttribute final F filter, @RequestBody final byte[] body,
        @RequestHeader(value = HttpHeaders.CONTENT_TYPE, required = false) @Nullable final String contentType,
        @RequestHeader(value = BulkPreferHeaderParser.PREFER_HEADER, required = false)
        @Nullable final List<String> preferHeaders, @ModelAttribute final BulkQueryParams queryParams) {

        return Mono.defer(() -> {

            final BulkRequestContext context
                = resolveRequest(BulkOperation.PATCH_FILTERED, preferHeaders, queryParams, filter.toFilterRequest());
            final Patch shared
                = getPatchPayloadParser().parse(contentType, body, getAllowedStrategies(), getMergeDtoPatchParser());

            return scoped(scope -> getReactiveInputPortPatchFiltered().patchAllFiltered(scope, shared,
                filter.toFilterRequest(), getPatchApplier(), context.limits()))
                .next()
                .map(result -> filteredResponse(
                    BulkResponseShaper.shape(result, context.preferences().returnRepresentation()),
                    context.preferences()));
        });
    }
}
