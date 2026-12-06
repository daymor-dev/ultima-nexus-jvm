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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.filter;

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

import dev.daymor.ultimanexus.jvm.adapter.input.filter.InputAdapterPatchFiltered;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseBody;
import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedFilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkControllerSupport;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkPreferHeaderParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkQueryParams;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkRequestContext;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.MergeDtoPatchParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.PatchPayloadParser;

/**
 * Spring MVC controller interface for the predicate-driven
 * {@code PATCH_FILTERED} endpoint —
 * {@code PATCH /entities?<filter-fields>} with a single shared
 * patch document in the body, applied to every row matching the
 * typed filter record.
 *
 * <p>
 * The endpoint binds a {@link TypedFilterRequest} from the query
 * string, parses the patch document via the
 * {@link PatchPayloadParser} façade (which dispatches by
 * {@code Content-Type} to the merge-DTO / RFC 7396 / RFC 6902
 * parser), resolves the per-request preferences and effective
 * limits, delegates to the generated
 * {@link InputAdapterPatchFiltered} to run the filtered patch, and
 * encodes the returned {@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult} into the response via
 * {@link BulkControllerSupport#filteredResponse} (always
 * {@code 200 OK}; body per {@code Prefer: return=…}).
 * </p>
 *
 * <p>
 * This interface deliberately does not extend any unfiltered-PATCH
 * parent (Spring MVC {@code Ambiguous mapping}); the empty-filter
 * case is handled here through {@code FilterRequest.empty()} and
 * the {@code ?confirmEmpty=true} escape hatch.
 * </p>
 *
 * @param  <F>         The typed filter-request record bound from
 *                     query parameters.
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and
 *                     Serializable.
 * @param  <M>         The {@link Identifiable} model type.
 * @author             Malcolm Rozé
 * @see                InputAdapterPatchFiltered
 * @see                PatchPayloadParser
 * @since              0.9.0
 */
public interface MvcControllerPatchFiltered<F extends TypedFilterRequest,
    I extends Comparable<? super I> & Serializable, I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable,
    M extends Identifiable<I_ADAPTED>> extends BulkControllerSupport {

    /**
     * Returns the {@link PatchPayloadParser} façade used to resolve
     * the inbound {@code Content-Type}, validate it against
     * {@link #getAllowedStrategies()}, and dispatch to the matching
     * parser.
     *
     * @return The façade (never {@code null}).
     */
    PatchPayloadParser getPatchPayloadParser();

    /**
     * Returns the per-entity allow-list of accepted PATCH
     * strategies.
     *
     * @return The allow-list (never empty).
     */
    Set<PatchStrategy> getAllowedStrategies();

    /**
     * Returns the per-entity partial-DTO parser, or {@code null}
     * when {@link PatchStrategy#MERGE_DTO} is not in
     * {@link #getAllowedStrategies()}.
     *
     * @return The parser or {@code null}.
     */
    @Nullable
    MergeDtoPatchParser<?> getMergeDtoPatchParser();

    /**
     * Returns the input adapter that applies the parsed patch to
     * every matching row through the service layer.
     *
     * @return The input adapter (never {@code null}).
     */
    InputAdapterPatchFiltered<F, I, I_ADAPTED, M, BulkResponseBody> getInputAdapterPatchFiltered();

    /**
     * {@code PATCH} endpoint applying the shared patch to every
     * row matching {@code filter}.
     *
     * @param  filter        The typed filter record bound from query
     *                       parameters.
     * @param  body          The raw HTTP body — the patch document
     *                       parsed per its {@code Content-Type}.
     * @param  contentType   The inbound {@code Content-Type} header
     *                       (may be absent — falls back to the
     *                       configured default strategy).
     * @param  preferHeaders The raw {@code Prefer:} header values,
     *                       or {@code null} when absent.
     * @param  queryParams   The bound bulk query parameters.
     * @return               A {@link ResponseEntity} carrying the
     *                       encoded {@code BulkResult}.
     */
    @PatchMapping(value = {
        "", "/"
    }, consumes = {
        MediaType.APPLICATION_JSON_VALUE, "application/merge-patch+json", "application/json-patch+json"
    })
    default ResponseEntity<?> patchAllFiltered(
        @ModelAttribute final F filter, @RequestBody final byte[] body,
        @RequestHeader(value = HttpHeaders.CONTENT_TYPE, required = false) @Nullable final String contentType,
        @RequestHeader(value = BulkPreferHeaderParser.PREFER_HEADER, required = false)
        @Nullable final List<String> preferHeaders, @ModelAttribute final BulkQueryParams queryParams) {

        final BulkRequestContext context
            = resolveRequest(BulkOperation.PATCH_FILTERED, preferHeaders, queryParams, filter.toFilterRequest());
        final Patch shared
            = getPatchPayloadParser().parse(contentType, body, getAllowedStrategies(), getMergeDtoPatchParser());
        final BulkResponseBody responseBody = getInputAdapterPatchFiltered().patchAllFiltered(filter, shared,
            context.limits(), context.preferences().returnRepresentation());
        return filteredResponse(responseBody, context.preferences());
    }
}
