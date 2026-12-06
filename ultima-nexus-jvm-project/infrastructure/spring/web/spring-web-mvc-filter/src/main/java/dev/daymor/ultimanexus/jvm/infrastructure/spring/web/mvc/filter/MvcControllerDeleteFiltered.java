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
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestHeader;

import dev.daymor.ultimanexus.jvm.adapter.input.filter.InputAdapterDeleteFiltered;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseBody;
import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedFilterRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkControllerSupport;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkPreferHeaderParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkQueryParams;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkRequestContext;

/**
 * Spring MVC controller interface for the predicate-driven
 * {@code DELETE_FILTERED} endpoint —
 * {@code DELETE /entities?<filter-fields>}, removing every row
 * matching the typed filter record.
 *
 * <p>
 * The endpoint binds a {@link TypedFilterRequest} from the query
 * string, resolves the per-request preferences and effective
 * limits, delegates to the generated
 * {@link InputAdapterDeleteFiltered} to run the filtered delete,
 * and encodes the returned {@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult} into the response
 * via {@link BulkControllerSupport#filteredResponse} (always
 * {@code 200 OK}; body per {@code Prefer: return=…}). Per the
 * conservative defaults, an unfiltered {@code DELETE} (no
 * predicate, no {@code ?confirmEmpty=true}) fails the
 * {@link BulkControllerSupport} unfiltered-write guard with
 * HTTP 422.
 * </p>
 *
 * <p>
 * This interface deliberately does not extend any unfiltered-DELETE
 * parent (Spring MVC {@code Ambiguous mapping}); the empty-filter
 * case is handled here through {@code FilterRequest.empty()}.
 * </p>
 *
 * @param  <F>         The typed filter-request record bound from
 *                     query parameters.
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and
 *                     Serializable.
 * @author             Malcolm Rozé
 * @see                InputAdapterDeleteFiltered
 * @since              0.9.0
 */
public interface MvcControllerDeleteFiltered<F extends TypedFilterRequest,
    I extends Comparable<? super I> & Serializable, I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable>
    extends BulkControllerSupport {

    /**
     * Returns the input adapter that runs the filtered delete
     * through the service layer.
     *
     * @return The input adapter (never {@code null}).
     */
    InputAdapterDeleteFiltered<F, I, I_ADAPTED, BulkResponseBody> getInputAdapterDeleteFiltered();

    /**
     * The operation whose unfiltered-write policy guards a request that names no filter:
     * {@code DELETE_FILTERED} unless the entity lists {@code DELETE_ALL}, which then has the say.
     *
     * @return The guarded operation.
     */
    default BulkOperation unfilteredDeleteOperation() {

        return BulkOperation.DELETE_FILTERED;
    }

    /**
     * {@code DELETE} endpoint removing every row matching
     * {@code filter}.
     *
     * @param  filter        The typed filter record bound from query
     *                       parameters.
     * @param  preferHeaders The raw {@code Prefer:} header values,
     *                       or {@code null} when absent.
     * @param  queryParams   The bound bulk query parameters.
     * @return               A {@link ResponseEntity} carrying the
     *                       encoded {@code BulkResult}.
     */
    @DeleteMapping({
        "", "/"
    })
    default ResponseEntity<?> deleteAllFiltered(
        @ModelAttribute final F filter, @RequestHeader(value = BulkPreferHeaderParser.PREFER_HEADER, required = false)
        @Nullable final List<String> preferHeaders, @ModelAttribute final BulkQueryParams queryParams) {

        final BulkRequestContext context
            = resolveRequest(unfilteredDeleteOperation(), preferHeaders, queryParams, filter.toFilterRequest());
        final BulkResponseBody body = getInputAdapterDeleteFiltered().deleteAllFiltered(filter, context.limits(),
            context.preferences().returnRepresentation());
        return filteredResponse(body, context.preferences());
    }
}
