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

import jakarta.validation.groups.Default;

import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import dev.daymor.ultimanexus.jvm.adapter.input.bulk.InputAdapterSaveAll;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseBody;
import dev.daymor.ultimanexus.jvm.application.contract.writable.RequiredOnCreate;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkControllerSupport;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkPreferHeaderParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkQueryParams;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkRequestContext;

/**
 * Spring MVC controller interface for the body-driven {@code SAVE_ALL}
 * endpoint — {@code POST /entities/${ultima-nexus.bulk.path-segment}}.
 *
 * <p>
 * The endpoint accepts a {@link BulkRequest} of input DTOs (Spring
 * resolves the generic {@code IN} type from the implementing
 * {@code @RestController} class), resolves the per-request
 * preferences and effective limits via
 * {@link BulkControllerSupport#resolveRequest}, delegates to the
 * generated {@link InputAdapterSaveAll} to run the bulk save, and
 * encodes the returned {@link dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult} into the response via
 * {@link BulkControllerSupport#bodyDrivenResponse} — resolving the
 * status ({@code 200}/{@code 207}) and the body shape
 * ({@code Prefer: return=…}). Idempotency-key replay is wired by
 * the auto-configuration as a cross-cutting interceptor.
 * </p>
 *
 * <p>
 * Every item is validated with the groups a single create uses — the default
 * group plus {@link RequiredOnCreate} — before anything is written: the
 * {@link BulkItemValidationAdvice} cascades the body's validation into the
 * items, so one invalid item answers {@code 400 Bad Request} naming its field
 * by position ({@code items[2].name}) and no item is stored.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/items")
 * public class MyController implements MvcControllerSaveAll<UUID, Long, Dto, Item> {
 *
 *     // accessors returning the BulkProperties + parsers + encoder + adapter ...
 * }
 * }
 *
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and Serializable.
 * @param  <IN>        The input DTO type carried by the bulk request items.
 * @param  <M>         The {@link Identifiable} model type.
 * @author             Malcolm Rozé
 * @see                InputAdapterSaveAll
 * @since              0.9.0
 */
public interface MvcControllerSaveAll<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, IN, M extends Identifiable<I_ADAPTED>>
    extends BulkControllerSupport {

    /**
     * Returns the input adapter that maps the inbound DTOs to the
     * domain model and runs the bulk save through the service layer.
     *
     * @return The input adapter (never {@code null}).
     */
    InputAdapterSaveAll<I, I_ADAPTED, IN, M, BulkResponseBody> getInputAdapterSaveAll();

    /**
     * {@code POST} endpoint creating every item in {@code request}.
     *
     * @param  request       The parsed bulk envelope; bound by
     *                       Spring from the JSON body.
     * @param  preferHeaders The raw {@code Prefer:} header values,
     *                       or {@code null} when absent.
     * @param  queryParams   The bound bulk query parameters
     *                       ({@code ?dryRun}, {@code ?limit},
     *                       {@code ?order}, {@code ?confirmEmpty}).
     * @return               A {@link ResponseEntity} carrying the
     *                       encoded {@code BulkResult}.
     */
    @PostMapping(value = "/${ultima-nexus.bulk.path-segment:bulk}", consumes = MediaType.APPLICATION_JSON_VALUE)
    default ResponseEntity<?> saveAll(@Validated({
        Default.class, RequiredOnCreate.class
    }) @RequestBody final BulkRequest<IN> request,
        @RequestHeader(value = BulkPreferHeaderParser.PREFER_HEADER, required = false)
        @Nullable final List<String> preferHeaders, @ModelAttribute final BulkQueryParams queryParams) {

        final BulkRequestContext context = resolveRequest(BulkOperation.SAVE_ALL, preferHeaders, queryParams);
        final BulkRequest<IN> effectiveRequest
            = request.withEffectiveStrictHandling(context.preferences().strictHandling());
        final BulkResponseBody body = getInputAdapterSaveAll().saveAll(effectiveRequest, context.limits(),
            context.preferences().returnRepresentation());
        return bodyDrivenResponse(body, context.preferences());
    }
}
