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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.bulk;

import java.io.Serializable;
import java.util.List;

import jakarta.validation.Valid;

import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import dev.daymor.ultimanexus.jvm.adapter.input.bulk.InputAdapterUpdateAll;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseBody;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkControllerSupport;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkPreferHeaderParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkQueryParams;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkRequestContext;

/**
 * Spring MVC controller interface for the body-driven {@code UPDATE_ALL}
 * endpoint — {@code PUT /entities/${ultima-nexus.bulk.path-segment}}.
 *
 * <p>
 * The endpoint accepts a {@link BulkRequest} of replacement DTOs
 * (each item must carry the target identifier — a {@code null} id
 * fails the per-item update with HTTP 400 inside the result
 * envelope), resolves the per-request preferences and effective
 * limits, delegates to the generated {@link InputAdapterUpdateAll}
 * to run the bulk update, and encodes the returned
 * {@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult} into the response via
 * {@link BulkControllerSupport#bodyDrivenResponse}.
 * </p>
 *
 * <p>
 * Every item is validated with the groups a single replacement uses before
 * anything is written: the {@link BulkItemValidationAdvice} cascades the
 * body's validation into the items, so one invalid item answers
 * {@code 400 Bad Request} naming its field by position
 * ({@code items[2].name}) and no item is stored.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/items")
 * public class MyController implements MvcControllerUpdateAll<UUID, UUID, ItemRequest, Item> {
 *
 *     // accessors returning the BulkProperties + parsers + encoder + adapter ...
 * }
 * }
 *
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and Serializable.
 * @param  <IN>        The replacement-DTO type carried by the bulk
 *                     request items.
 * @param  <M>         The {@link Identifiable} model type.
 * @author             Malcolm Rozé
 * @see                InputAdapterUpdateAll
 * @since              0.9.0
 */
public interface MvcControllerUpdateAll<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, IN, M extends Identifiable<I_ADAPTED>>
    extends BulkControllerSupport {

    /**
     * Returns the input adapter that maps the inbound DTOs to the
     * domain model and runs the bulk update through the service
     * layer.
     *
     * @return The input adapter (never {@code null}).
     */
    InputAdapterUpdateAll<I, I_ADAPTED, IN, M, BulkResponseBody> getInputAdapterUpdateAll();

    /**
     * {@code PUT} endpoint replacing every item in {@code request}.
     *
     * @param  request       The parsed bulk envelope; bound by
     *                       Spring from the JSON body.
     * @param  preferHeaders The raw {@code Prefer:} header values,
     *                       or {@code null} when absent.
     * @param  queryParams   The bound bulk query parameters.
     * @return               A {@link ResponseEntity} carrying the
     *                       encoded {@code BulkResult}.
     */
    @PutMapping(value = "/${ultima-nexus.bulk.path-segment:bulk}", consumes = MediaType.APPLICATION_JSON_VALUE)
    default ResponseEntity<?> updateAll(
        @Valid @RequestBody final BulkRequest<IN> request,
        @RequestHeader(value = BulkPreferHeaderParser.PREFER_HEADER, required = false)
        @Nullable final List<String> preferHeaders, @ModelAttribute final BulkQueryParams queryParams) {

        final BulkRequestContext context = resolveRequest(BulkOperation.UPDATE_ALL, preferHeaders, queryParams);
        final BulkRequest<IN> effectiveRequest
            = request.withEffectiveStrictHandling(context.preferences().strictHandling());
        final BulkResponseBody body = getInputAdapterUpdateAll().updateAll(effectiveRequest, context.limits(),
            context.preferences().returnRepresentation());
        return bodyDrivenResponse(body, context.preferences());
    }
}
