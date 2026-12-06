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
import java.util.function.Function;

import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseShaper;
import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedFilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortUpdateFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkControllerSupport;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkPreferHeaderParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkQueryParams;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkRequestContext;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest.ReactiveRequestScope;

/**
 * Spring WebFlux controller interface for the predicate-driven {@code UPDATE_FILTERED} endpoint -
 * {@code PUT /entities?<filter>}.
 *
 * <p>
 * The reactive peer of the blocking {@code MvcControllerUpdateFiltered}, with the same wire contract: one
 * template body replaces every row the typed filter matches, and the response is the aggregate
 * {@code BulkResult} with the number of rows replaced.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/items")
 * public class ItemController implements ReactiveControllerUpdateFiltered<ItemFilterRequest, UUID, ItemRequest, Item> {
 *
 *     // accessors returning the service and the BulkProperties + parsers + encoder ...
 * }
 * }
 *
 * @param  <F>  The typed filter request bound from the query string.
 * @param  <I>  The ID of type Comparable and Serializable.
 * @param  <IN> The request body type.
 * @param  <M>  The {@link Identifiable} model.
 * @author      Malcolm Rozé
 * @see         ReactiveInputPortUpdateFiltered
 * @since       0.9.0
 */
public interface ReactiveControllerUpdateFiltered<F extends TypedFilterRequest,
    I extends Comparable<? super I> & Serializable, IN, M extends Identifiable<I>>
    extends BulkControllerSupport, ReactiveRequestScope {

    /**
     * Returns the input port that runs the filtered replace.
     *
     * @return The reactive input port (never {@code null}).
     */
    ReactiveInputPortUpdateFiltered<I, M> getReactiveInputPortUpdateFiltered();

    /**
     * Maps the request body to the template model.
     *
     * @return The request mapper.
     */
    Function<IN, M> updateRequestMapper();

    /**
     * {@code PUT} endpoint replacing every row the filter matches.
     *
     * @param  filter        The typed filter request.
     * @param  template      The replacement every matched row takes.
     * @param  preferHeaders The raw {@code Prefer:} header values, or {@code null} when absent.
     * @param  queryParams   The bound bulk query parameters.
     * @return               A {@link ResponseEntity} carrying the encoded aggregate {@code BulkResult}.
     */
    @PutMapping(value = {
        "", "/"
    }, consumes = MediaType.APPLICATION_JSON_VALUE)
    default Mono<ResponseEntity<?>> updateAllFiltered(
        @ModelAttribute final F filter, @Validated @RequestBody final IN template,
        @RequestHeader(value = BulkPreferHeaderParser.PREFER_HEADER, required = false)
        @Nullable final List<String> preferHeaders, @ModelAttribute final BulkQueryParams queryParams) {

        return Mono.defer(() -> {

            final BulkRequestContext context
                = resolveRequest(BulkOperation.UPDATE_FILTERED, preferHeaders, queryParams, filter.toFilterRequest());
            final M model = updateRequestMapper().apply(template);

            return scoped(scope -> getReactiveInputPortUpdateFiltered().updateAllFiltered(scope, model,
                filter.toFilterRequest(), context.limits()))
                .next()
                .map(result -> filteredResponse(
                    BulkResponseShaper.shape(result, context.preferences().returnRepresentation()),
                    context.preferences()));
        });
    }
}
