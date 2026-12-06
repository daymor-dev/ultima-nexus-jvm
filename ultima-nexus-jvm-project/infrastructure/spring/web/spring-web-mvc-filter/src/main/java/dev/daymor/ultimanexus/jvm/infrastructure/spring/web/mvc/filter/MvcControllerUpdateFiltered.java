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

import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import dev.daymor.ultimanexus.jvm.adapter.input.filter.InputAdapterUpdateFiltered;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseBody;
import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedFilterRequest;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkControllerSupport;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkPreferHeaderParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkQueryParams;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkRequestContext;

/**
 * Spring MVC controller interface for the predicate-driven
 * {@code UPDATE_FILTERED} endpoint —
 * {@code PUT /entities?<filter-fields>} with a single replacement
 * template DTO in the body, applied to every row matching the
 * typed filter record.
 *
 * <p>
 * The endpoint binds a {@link TypedFilterRequest} from the query
 * string (Spring's implicit {@code @ModelAttribute} populates only
 * components present on the per-entity record — the typed record
 * IS the allow-list; structurally-impossible to filter on an
 * unknown field), resolves the per-request preferences and
 * effective limits via {@link BulkControllerSupport#resolveRequest},
 * delegates to the generated {@link InputAdapterUpdateFiltered} to
 * run the filtered update, and encodes the returned
 * {@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult} into the response via
 * {@link BulkControllerSupport#filteredResponse} (always
 * {@code 200 OK}; body per {@code Prefer: return=…}).
 * </p>
 *
 * <p>
 * This interface deliberately does not extend any unfiltered-PUT
 * parent: inheriting two {@code default @PutMapping} methods on
 * the same path triggers Spring MVC's {@code Ambiguous mapping}
 * error at startup. The empty-filter case is handled by this
 * endpoint itself — the adapter routes {@code FilterRequest.empty()}
 * through the same filtered-write port, and the
 * {@code ?confirmEmpty=true} escape hatch authorises the
 * whole-collection write under {@code ENFORCE}.
 * </p>
 *
 * @param  <F>         The typed filter-request record bound from
 *                     query parameters.
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and
 *                     Serializable.
 * @param  <IN>        The replacement-template DTO type bound from
 *                     the JSON body.
 * @param  <M>         The {@link Identifiable} model type.
 * @author             Malcolm Rozé
 * @see                InputAdapterUpdateFiltered
 * @since              0.9.0
 */
public interface MvcControllerUpdateFiltered<F extends TypedFilterRequest,
    I extends Comparable<? super I> & Serializable, I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, IN,
    M extends Identifiable<I_ADAPTED>> extends BulkControllerSupport {

    /**
     * Returns the input adapter that maps the inbound replacement
     * DTO to the domain model and runs the filtered update through
     * the service layer.
     *
     * @return The input adapter (never {@code null}).
     */
    InputAdapterUpdateFiltered<F, I, I_ADAPTED, IN, M, BulkResponseBody> getInputAdapterUpdateFiltered();

    /**
     * {@code PUT} endpoint applying {@code template} to every row
     * matching {@code filter}.
     *
     * @param  filter        The typed filter record bound from query
     *                       parameters.
     * @param  template      The replacement-template DTO bound from
     *                       the JSON body.
     * @param  preferHeaders The raw {@code Prefer:} header values,
     *                       or {@code null} when absent.
     * @param  queryParams   The bound bulk query parameters.
     * @return               A {@link ResponseEntity} carrying the
     *                       encoded {@code BulkResult}.
     */
    @PutMapping(value = {
        "", "/"
    }, consumes = MediaType.APPLICATION_JSON_VALUE)
    default ResponseEntity<?> updateAllFiltered(
        @ModelAttribute final F filter, @RequestBody final IN template,
        @RequestHeader(value = BulkPreferHeaderParser.PREFER_HEADER, required = false)
        @Nullable final List<String> preferHeaders, @ModelAttribute final BulkQueryParams queryParams) {

        final BulkRequestContext context
            = resolveRequest(BulkOperation.UPDATE_FILTERED, preferHeaders, queryParams, filter.toFilterRequest());
        final BulkResponseBody body = getInputAdapterUpdateFiltered().updateAllFiltered(filter, template,
            context.limits(), context.preferences().returnRepresentation());
        return filteredResponse(body, context.preferences());
    }
}
