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

import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestHeader;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseShaper;
import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedFilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortDeleteFiltered;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkControllerSupport;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkPreferHeaderParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkQueryParams;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkRequestContext;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest.ReactiveRequestScope;

/**
 * Spring WebFlux controller interface for the predicate-driven {@code DELETE_FILTERED} and {@code DELETE_ALL}
 * endpoint - {@code DELETE /entities?<filter>}.
 *
 * <p>
 * The reactive peer of the blocking {@code MvcControllerDeleteFiltered}, with the same wire contract: the typed
 * filter is bound from the query string, the response is the aggregate {@code BulkResult} with the number of
 * rows removed, and a request naming no filter is held by the unfiltered-write policy of
 * {@link #unfilteredDeleteOperation()} before anything is read.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/items")
 * public class ItemController implements ReactiveControllerDeleteFiltered<ItemFilterRequest, UUID> {
 *
 *     // accessors returning the service and the BulkProperties + parsers + encoder ...
 * }
 * }
 *
 * @param  <F> The typed filter request bound from the query string.
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortDeleteFiltered
 * @since      0.9.0
 */
public interface ReactiveControllerDeleteFiltered<F extends TypedFilterRequest,
    I extends Comparable<? super I> & Serializable> extends BulkControllerSupport, ReactiveRequestScope {

    /**
     * Returns the input port that runs the filtered delete.
     *
     * @return The reactive input port (never {@code null}).
     */
    ReactiveInputPortDeleteFiltered<I> getReactiveInputPortDeleteFiltered();

    /**
     * The operation whose unfiltered-write policy guards a request that names no filter: {@code DELETE_FILTERED}
     * unless the entity lists {@code DELETE_ALL}, which then has the say.
     *
     * @return The guarded operation.
     */
    default BulkOperation unfilteredDeleteOperation() {

        return BulkOperation.DELETE_FILTERED;
    }

    /**
     * {@code DELETE} endpoint removing every row the filter matches.
     *
     * @param  filter        The typed filter request.
     * @param  preferHeaders The raw {@code Prefer:} header values, or {@code null} when absent.
     * @param  queryParams   The bound bulk query parameters.
     * @return               A {@link ResponseEntity} carrying the encoded aggregate {@code BulkResult}.
     */
    @DeleteMapping({
        "", "/"
    })
    default Mono<ResponseEntity<?>> deleteAllFiltered(
        @ModelAttribute final F filter, @RequestHeader(value = BulkPreferHeaderParser.PREFER_HEADER, required = false)
        @Nullable final List<String> preferHeaders, @ModelAttribute final BulkQueryParams queryParams) {

        return Mono.defer(() -> {

            final BulkRequestContext context
                = resolveRequest(unfilteredDeleteOperation(), preferHeaders, queryParams, filter.toFilterRequest());

            return scoped(scope -> getReactiveInputPortDeleteFiltered().deleteAllFiltered(scope,
                filter.toFilterRequest(), context.limits()))
                .next()
                .map(result -> filteredResponse(
                    BulkResponseShaper.shape(result, context.preferences().returnRepresentation()),
                    context.preferences()));
        });
    }
}
