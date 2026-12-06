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
import java.util.Set;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;
import org.springframework.core.convert.ConversionService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseShaper;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortPatchAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkControllerSupport;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkPreferHeaderParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkQueryParams;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkRequestContext;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkRequestParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.PatchAllEnvelope;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.BodyDeserializer;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.PatchContentTypeNegotiator;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest.ReactiveRequestScope;

/**
 * Spring WebFlux controller interface for the body-driven {@code PATCH_ALL} endpoint -
 * {@code PATCH /entities/${ultima-nexus.bulk.path-segment}}.
 *
 * <p>
 * The reactive peer of the blocking {@code MvcControllerPatchAll}, with the same wire contract: the body is an
 * envelope of {@code {id, patch}} items in the negotiated patch dialect ({@code application/merge-patch+json}
 * or {@code application/json-patch+json}); item {@code n} patches the row its {@code id} names. An identifier
 * that does not convert to the entity's identifier type refuses the whole request with {@code 400}. The
 * result is encoded as {@code 200}/{@code 207} with the body shape {@code Prefer: return=...} asks for, each
 * patched entity mapped back to the response type a single patch answers with.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/items")
 * public class ItemController implements ReactiveControllerPatchAll<UUID, Item, ItemResponse> {
 *
 *     // accessors returning the service, the patch collaborators and the BulkProperties + parsers + encoder ...
 * }
 * }
 *
 * @param  <I>   The ID of type Comparable and Serializable.
 * @param  <M>   The {@link Identifiable} model type.
 * @param  <OUT> The response type each patched item is reported as.
 * @author       Malcolm Rozé
 * @see          ReactiveInputPortPatchAll
 * @since        0.9.0
 */
// The envelope handler genuinely touches the bulk, patch, conversion and web types of one request.
@SuppressWarnings("PMD.ExcessiveImports")
public interface ReactiveControllerPatchAll<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>,
    OUT> extends BulkControllerSupport, ReactiveRequestScope {

    /**
     * Returns the patch dialects the entity accepts.
     *
     * @return The allowed strategies.
     */
    Set<PatchStrategy> getAllowedStrategies();

    /**
     * Returns the negotiator resolving the dialect from the {@code Content-Type}.
     *
     * @return The negotiator (never {@code null}).
     */
    PatchContentTypeNegotiator getPatchContentTypeNegotiator();

    /**
     * Returns the deserializer reading the envelope body.
     *
     * @return The deserializer (never {@code null}).
     */
    BodyDeserializer getBodyDeserializer();

    /**
     * Returns the parser reading the patch envelope.
     *
     * @return The parser (never {@code null}).
     */
    BulkRequestParser getBulkRequestParser();

    /**
     * Returns the service converting the envelope's raw identifiers.
     *
     * @return The conversion service (never {@code null}).
     */
    ConversionService getConversionService();

    /**
     * Returns the entity's identifier type.
     *
     * @return The identifier class (never {@code null}).
     */
    Class<I> getIdAdaptedType();

    /**
     * Returns the input port that runs the bulk patch.
     *
     * @return The reactive input port (never {@code null}).
     */
    ReactiveInputPortPatchAll<I, M> getReactiveInputPortPatchAll();

    /**
     * Returns the applier merging a patch into a loaded row.
     *
     * @return The applier (never {@code null}).
     */
    PatchApplier<M> getPatchApplier();

    /**
     * Returns the mapping from a patched model to the reported item.
     *
     * @return The response mapper (never {@code null}).
     */
    Function<M, OUT> patchResponseMapper();

    /**
     * {@code PATCH} endpoint patching the row every envelope item names.
     *
     * @param  body          The raw envelope bytes.
     * @param  contentType   The request {@code Content-Type}, or {@code null} when absent.
     * @param  preferHeaders The raw {@code Prefer:} header values, or {@code null} when absent.
     * @param  queryParams   The bound bulk query parameters.
     * @return               A {@link ResponseEntity} carrying the encoded {@code BulkResult}.
     */
    @PatchMapping(value = "/${ultima-nexus.bulk.path-segment:bulk}", consumes = {
        "application/merge-patch+json", "application/json-patch+json"
    })
    default Mono<ResponseEntity<?>> patchAll(
        @RequestBody final byte[] body,
        @RequestHeader(value = HttpHeaders.CONTENT_TYPE, required = false) @Nullable final String contentType,
        @RequestHeader(value = BulkPreferHeaderParser.PREFER_HEADER, required = false)
        @Nullable final List<String> preferHeaders, @ModelAttribute final BulkQueryParams queryParams) {

        return Mono.defer(() -> {

            final BulkRequestContext context = resolveRequest(BulkOperation.PATCH_ALL, preferHeaders, queryParams);
            final PatchStrategy strategy
                = getPatchContentTypeNegotiator().negotiate(contentType, getAllowedStrategies());
            final PatchAllEnvelope envelope
                = getBulkRequestParser().parsePatchEnvelope(body, getBodyDeserializer(), strategy);
            final List<I> targetIds
                = PatchTargetIds.convert(envelope.targetIds(), getConversionService(), getIdAdaptedType());
            final BulkRequest<Patch> request
                = envelope.request().withEffectiveStrictHandling(context.preferences().strictHandling());

            return scoped(scope -> getReactiveInputPortPatchAll().patchAll(scope, request, targetIds, getPatchApplier(),
                context.limits())).next()
                .map(result -> bodyDrivenResponse(BulkResponseShaper.shape(result.map(patchResponseMapper()),
                    context.preferences().returnRepresentation()), context.preferences()));
        });
    }
}
