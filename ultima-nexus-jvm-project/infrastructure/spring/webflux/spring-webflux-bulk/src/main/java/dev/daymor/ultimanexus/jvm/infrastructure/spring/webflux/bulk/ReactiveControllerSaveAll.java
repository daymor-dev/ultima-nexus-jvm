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

import jakarta.validation.groups.Default;

import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseShaper;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.writable.RequiredOnCreate;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortSaveAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkControllerSupport;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkPreferHeaderParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkQueryParams;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkRequestContext;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest.ReactiveRequestScope;

/**
 * Spring WebFlux controller interface for the body-driven {@code SAVE_ALL} endpoint -
 * {@code POST /entities/${ultima-nexus.bulk.path-segment}}.
 *
 * <p>
 * The reactive peer of the blocking {@code MvcControllerSaveAll}, with the same wire contract: the endpoint
 * accepts a {@link BulkRequest} of input DTOs, resolves the per-request preferences and limits through
 * {@link BulkControllerSupport#resolveRequest}, creates the items through the reactive
 * {@link ReactiveInputPortSaveAll} and encodes the {@link BulkResult} through
 * {@link BulkControllerSupport#bodyDrivenResponse}, which resolves the status ({@code 200}/{@code 207}) and the
 * body shape ({@code Prefer: return=...}). Each item's entity is mapped back to the response type the single
 * create answers with, so a bulk create never discloses more than a single one.
 * </p>
 *
 * <p>
 * Every item is validated with the groups a single create uses - the default group plus
 * {@link RequiredOnCreate} - before anything is written: the {@code ReactiveBulkItemValidationAdvice} cascades
 * the body's validation into the items, so one invalid item answers {@code 400 Bad Request} naming its field by
 * position ({@code items[2].name}) and no item is stored.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/items")
 * public class ItemController implements ReactiveControllerSaveAll<UUID, ItemRequest, Item, ItemResponse> {
 *
 *     // accessors returning the service, the mappers and the BulkProperties + parsers + encoder ...
 * }
 * }
 *
 * @param  <I>   The ID of type Comparable and Serializable.
 * @param  <IN>  The input DTO type carried by the bulk request items.
 * @param  <M>   The {@link Identifiable} model type.
 * @param  <OUT> The response type each created item is reported as.
 * @author       Malcolm Rozé
 * @see          ReactiveInputPortSaveAll
 * @since        0.9.0
 */
public interface ReactiveControllerSaveAll<I extends Comparable<? super I> & Serializable, IN,
    M extends Identifiable<I>, OUT> extends BulkControllerSupport, ReactiveRequestScope {

    /**
     * Returns the input port that runs the bulk create.
     *
     * @return The reactive input port (never {@code null}).
     */
    ReactiveInputPortSaveAll<I, M> getReactiveInputPortSaveAll();

    /**
     * Returns the mapping from an inbound item to the model.
     *
     * @return The request mapper (never {@code null}).
     */
    Function<IN, M> saveRequestMapper();

    /**
     * Returns the mapping from a created model to the reported item.
     *
     * @return The response mapper (never {@code null}).
     */
    Function<M, OUT> saveResponseMapper();

    /**
     * Runs the bulk create for the resolved request context.
     *
     * @param  models  the model-side request.
     * @param  context the resolved preferences and limits.
     * @return         a publisher emitting the single result.
     */
    default Mono<BulkResult<M>> createAll(final BulkRequest<M> models, final BulkRequestContext context) {

        return scoped(scope -> getReactiveInputPortSaveAll().saveAll(models, context.limits())).next();
    }

    /**
     * {@code POST} endpoint creating every item in {@code request}.
     *
     * @param  request       The parsed bulk envelope; bound by Spring from the JSON body.
     * @param  preferHeaders The raw {@code Prefer:} header values, or {@code null} when absent.
     * @param  queryParams   The bound bulk query parameters ({@code ?dryRun}, {@code ?limit}, {@code ?order},
     *                       {@code ?confirmEmpty}).
     * @return               A {@link ResponseEntity} carrying the encoded {@code BulkResult}.
     */
    @PostMapping(value = "/${ultima-nexus.bulk.path-segment:bulk}", consumes = MediaType.APPLICATION_JSON_VALUE)
    default Mono<ResponseEntity<?>> saveAll(@Validated({
        Default.class, RequiredOnCreate.class
    }) @RequestBody final BulkRequest<IN> request,
        @RequestHeader(value = BulkPreferHeaderParser.PREFER_HEADER, required = false)
        @Nullable final List<String> preferHeaders, @ModelAttribute final BulkQueryParams queryParams) {

        return Mono.defer(() -> {

            final BulkRequestContext context = resolveRequest(BulkOperation.SAVE_ALL, preferHeaders, queryParams);
            final BulkRequest<M> models
                = request.withEffectiveStrictHandling(context.preferences().strictHandling()).map(saveRequestMapper());

            return createAll(models, context)
                .map(result -> bodyDrivenResponse(BulkResponseShaper.shape(result.map(saveResponseMapper()),
                    context.preferences().returnRepresentation()), context.preferences()));
        });
    }
}
