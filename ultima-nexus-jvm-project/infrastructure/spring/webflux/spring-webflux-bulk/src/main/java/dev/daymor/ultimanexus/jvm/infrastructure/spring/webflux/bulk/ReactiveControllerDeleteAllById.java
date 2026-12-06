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
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseShaper;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortDeleteAllById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkControllerSupport;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkPreferHeaderParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkQueryParams;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkRequestContext;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest.ReactiveRequestScope;

/**
 * Spring WebFlux controller interface for the body-driven {@code DELETE_ALL_BY_ID} endpoint -
 * {@code DELETE /entities/${ultima-nexus.bulk.path-segment}}.
 *
 * <p>
 * The reactive peer of the blocking {@code MvcControllerDeleteAllById}, with the same wire contract: the body
 * is a {@link BulkRequest} whose items are the identifiers to delete; each outcome reports {@code DELETED} for
 * a removed row and {@code SKIPPED} for an identifier whose row was not there, and the status is
 * {@code 200}/{@code 207} like every bulk response.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/items")
 * public class ItemController implements ReactiveControllerDeleteAllById<UUID> {
 *
 *     // accessors returning the service and the BulkProperties + parsers + encoder ...
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortDeleteAllById
 * @since      0.9.0
 */
public interface ReactiveControllerDeleteAllById<I extends Comparable<? super I> & Serializable>
    extends BulkControllerSupport, ReactiveRequestScope {

    /**
     * Returns the input port that runs the bulk delete.
     *
     * @return The reactive input port (never {@code null}).
     */
    ReactiveInputPortDeleteAllById<I> getReactiveInputPortDeleteAllById();

    /**
     * {@code DELETE} endpoint removing the row every identifier names.
     *
     * @param  request       The parsed bulk envelope whose items are the identifiers.
     * @param  preferHeaders The raw {@code Prefer:} header values, or {@code null} when absent.
     * @param  queryParams   The bound bulk query parameters.
     * @return               A {@link ResponseEntity} carrying the encoded {@code BulkResult}.
     */
    @DeleteMapping(value = "/${ultima-nexus.bulk.path-segment:bulk}", consumes = MediaType.APPLICATION_JSON_VALUE)
    default Mono<ResponseEntity<?>> deleteAllById(
        @Validated @RequestBody final BulkRequest<I> request,
        @RequestHeader(value = BulkPreferHeaderParser.PREFER_HEADER, required = false)
        @Nullable final List<String> preferHeaders, @ModelAttribute final BulkQueryParams queryParams) {

        return Mono.defer(() -> {

            final BulkRequestContext context
                = resolveRequest(BulkOperation.DELETE_ALL_BY_ID, preferHeaders, queryParams);

            return scoped(
                scope -> getReactiveInputPortDeleteAllById().deleteAllById(scope, request.items(), context.limits()))
                .next()
                .map(result -> bodyDrivenResponse(
                    BulkResponseShaper.shape(result, context.preferences().returnRepresentation()),
                    context.preferences()));
        });
    }
}
