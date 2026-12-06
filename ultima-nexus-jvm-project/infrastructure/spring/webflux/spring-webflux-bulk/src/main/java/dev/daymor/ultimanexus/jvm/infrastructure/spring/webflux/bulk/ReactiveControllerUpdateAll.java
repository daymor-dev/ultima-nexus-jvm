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
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseShaper;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortUpdateAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkControllerSupport;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkPreferHeaderParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkQueryParams;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkRequestContext;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest.ReactiveRequestScope;

/**
 * Spring WebFlux controller interface for the body-driven {@code UPDATE_ALL} endpoint -
 * {@code PUT /entities/${ultima-nexus.bulk.path-segment}}.
 *
 * <p>
 * The reactive peer of the blocking {@code MvcControllerUpdateAll}, with the same wire contract: the endpoint
 * accepts a {@link BulkRequest} of replacement DTOs, each naming the row it replaces by its identifier, runs
 * them through the reactive {@link ReactiveInputPortUpdateAll} under the acting scope, and encodes the result
 * as {@code 200}/{@code 207} with the body shape {@code Prefer: return=...} asks for. Each updated entity is
 * mapped back to the response type a single replace answers with.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/items")
 * public class ItemController implements ReactiveControllerUpdateAll<UUID, ItemRequest, Item, ItemResponse> {
 *
 *     // accessors returning the service, the mappers and the BulkProperties + parsers + encoder ...
 * }
 * }
 *
 * @param  <I>   The ID of type Comparable and Serializable.
 * @param  <IN>  The input DTO type carried by the bulk request items.
 * @param  <M>   The {@link Identifiable} model type.
 * @param  <OUT> The response type each replaced item is reported as.
 * @author       Malcolm Rozé
 * @see          ReactiveInputPortUpdateAll
 * @since        0.9.0
 */
public interface ReactiveControllerUpdateAll<I extends Comparable<? super I> & Serializable, IN,
    M extends Identifiable<I>, OUT> extends BulkControllerSupport, ReactiveRequestScope {

    /**
     * Returns the input port that runs the bulk replace.
     *
     * @return The reactive input port (never {@code null}).
     */
    ReactiveInputPortUpdateAll<I, M> getReactiveInputPortUpdateAll();

    /**
     * Returns the mapping from an inbound item to the model.
     *
     * @return The request mapper (never {@code null}).
     */
    Function<IN, M> updateRequestMapper();

    /**
     * Returns the mapping from a replaced model to the reported item.
     *
     * @return The response mapper (never {@code null}).
     */
    Function<M, OUT> updateResponseMapper();

    /**
     * {@code PUT} endpoint replacing the row every item names.
     *
     * @param  request       The parsed bulk envelope; bound by Spring from the JSON body.
     * @param  preferHeaders The raw {@code Prefer:} header values, or {@code null} when absent.
     * @param  queryParams   The bound bulk query parameters.
     * @return               A {@link ResponseEntity} carrying the encoded {@code BulkResult}.
     */
    @PutMapping(value = "/${ultima-nexus.bulk.path-segment:bulk}", consumes = MediaType.APPLICATION_JSON_VALUE)
    default Mono<ResponseEntity<?>> updateAll(
        @Validated @RequestBody final BulkRequest<IN> request,
        @RequestHeader(value = BulkPreferHeaderParser.PREFER_HEADER, required = false)
        @Nullable final List<String> preferHeaders, @ModelAttribute final BulkQueryParams queryParams) {

        return Mono.defer(() -> {

            final BulkRequestContext context = resolveRequest(BulkOperation.UPDATE_ALL, preferHeaders, queryParams);
            final BulkRequest<M> models = request.withEffectiveStrictHandling(context.preferences().strictHandling())
                .map(updateRequestMapper());

            return scoped(scope -> getReactiveInputPortUpdateAll().updateAll(scope, models, context.limits())).next()
                .map(result -> bodyDrivenResponse(BulkResponseShaper.shape(result.map(updateResponseMapper()),
                    context.preferences().returnRepresentation()), context.preferences()));
        });
    }
}
