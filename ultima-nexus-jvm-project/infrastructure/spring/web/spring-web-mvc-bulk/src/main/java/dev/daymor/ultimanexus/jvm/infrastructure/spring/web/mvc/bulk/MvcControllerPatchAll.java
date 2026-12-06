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
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.core.convert.ConversionException;
import org.springframework.core.convert.ConversionService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import dev.daymor.ultimanexus.jvm.adapter.input.bulk.InputAdapterPatchAll;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseBody;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkControllerSupport;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkPreferHeaderParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkQueryParams;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkRequestContext;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkRequestParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.PatchAllEnvelope;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.BodyDeserializer;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.PatchContentTypeNegotiator;

/**
 * Spring MVC controller interface for the body-driven {@code PATCH_ALL}
 * endpoint —
 * {@code PATCH /entities/${ultima-nexus.bulk.path-segment}}.
 *
 * <p>
 * The endpoint accepts an envelope carrying one patch document per
 * target row, parallel-indexed with their identifiers:
 * </p>
 *
 * <pre>{@code
 * {
 *   "items": [
 *     {"id": "<target-id>", "patch": <merge-patch-object-or-json-patch-array>},
 *     ...
 *   ],
 *   "clientIds": [...optional],
 *   "strategy": "ALL_OR_NOTHING" | "PARTIAL" | "BEST_EFFORT" (optional),
 *   "strictHandling": true | false (optional)
 * }
 * }</pre>
 *
 * <p>
 * The wire-format strategy is resolved once from the request
 * {@code Content-Type} ({@code application/merge-patch+json} or
 * {@code application/json-patch+json}); each item's
 * {@code patch} field is dispatched accordingly. The partial-DTO
 * format ({@code application/json}, {@link PatchStrategy#MERGE_DTO})
 * is rejected with HTTP 415 under {@code PATCH_ALL} for now — the
 * typed partial-DTO bulk envelope shape is a planned codegen
 * extension. Single-row PATCH continues to accept all three formats.
 * </p>
 *
 * <p>
 * Each {@code items[i].id} value is converted to the typed
 * {@code I_ADAPTED} via Spring's {@link ConversionService}; the same
 * service the rest of the framework uses for path-variable and
 * query-parameter binding. The controller delegates to the
 * generated {@link InputAdapterPatchAll} and encodes the returned
 * {@code BulkResult} via
 * {@link BulkControllerSupport#bodyDrivenResponse}.
 * </p>
 *
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and Serializable.
 * @param  <M>         The {@link Identifiable} model type.
 * @author             Malcolm Rozé
 * @see                InputAdapterPatchAll
 * @see                BulkRequestParser#parsePatchEnvelope
 * @since              0.9.0
 */
public interface MvcControllerPatchAll<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, M extends Identifiable<I_ADAPTED>>
    extends BulkControllerSupport {

    /** Diagnostic prefix shared across per-item identifier-conversion error messages. */
    String CONVERSION_FAILURE_PREFIX = "PATCH_ALL envelope items[";

    /** Diagnostic suffix shared across per-item identifier-conversion error messages. */
    String CONVERSION_FAILURE_SUFFIX = "].id could not be converted to ";

    /**
     * Returns the per-entity allow-list of accepted PATCH
     * strategies — typically derived from
     * {@code @Patch(allowed = ...)} on the source record.
     *
     * @return The allow-list (never empty).
     */
    Set<PatchStrategy> getAllowedStrategies();

    /**
     * Returns the {@link PatchContentTypeNegotiator} that resolves
     * the inbound {@code Content-Type} to a {@link PatchStrategy}
     * and validates it against {@link #getAllowedStrategies()}.
     *
     * @return The negotiator (never {@code null}).
     */
    PatchContentTypeNegotiator getPatchContentTypeNegotiator();

    /**
     * Returns the serializer-agnostic body deserializer the envelope
     * parser uses to read the JSON tree.
     *
     * @return The deserializer (never {@code null}).
     */
    BodyDeserializer getBodyDeserializer();

    /**
     * Returns the {@link BulkRequestParser} that converts the raw
     * envelope bytes into a {@link PatchAllEnvelope}.
     *
     * @return The parser (never {@code null}).
     */
    BulkRequestParser getBulkRequestParser();

    /**
     * Returns the Spring {@link ConversionService} used to convert
     * each envelope-supplied identifier value to the typed
     * {@code I_ADAPTED}.
     *
     * @return The conversion service (never {@code null}).
     */
    ConversionService getConversionService();

    /**
     * Returns the typed identifier class used to convert each
     * envelope-supplied {@code items[i].id} value via
     * {@link #getConversionService()}.
     *
     * @return The identifier class (never {@code null}).
     */
    Class<I_ADAPTED> getIdAdaptedType();

    /**
     * Returns the input adapter that applies each per-target patch
     * through the service layer.
     *
     * @return The input adapter (never {@code null}).
     */
    InputAdapterPatchAll<I, I_ADAPTED, M, BulkResponseBody> getInputAdapterPatchAll();

    /**
     * {@code PATCH} endpoint applying the per-target patches in the
     * envelope to their corresponding rows.
     *
     * @param  body          The raw HTTP envelope body.
     * @param  contentType   The inbound {@code Content-Type} header
     *                       (may be absent — falls back to the
     *                       configured default strategy).
     * @param  preferHeaders The raw {@code Prefer:} header values,
     *                       or {@code null} when absent.
     * @param  queryParams   The bound bulk query parameters.
     * @return               A {@link ResponseEntity} carrying the
     *                       encoded {@code BulkResult}.
     */
    @PatchMapping(value = "/${ultima-nexus.bulk.path-segment:bulk}", consumes = {
        "application/merge-patch+json", "application/json-patch+json"
    })
    default ResponseEntity<?> patchAll(
        @RequestBody final byte[] body,
        @RequestHeader(value = HttpHeaders.CONTENT_TYPE, required = false) @Nullable final String contentType,
        @RequestHeader(value = BulkPreferHeaderParser.PREFER_HEADER, required = false)
        @Nullable final List<String> preferHeaders, @ModelAttribute final BulkQueryParams queryParams) {

        final PatchAllPreparation<I_ADAPTED> prepared = preparePatchAll(body, contentType, preferHeaders, queryParams);

        return bodyDrivenResponse(getInputAdapterPatchAll().patchAll(prepared.request(), prepared.targetIds(),
            prepared.context().limits(), prepared.context().preferences().returnRepresentation()),
            prepared.context().preferences());
    }

    /**
     * Resolves the per-request preferences and effective limits,
     * negotiates the wire-format strategy, parses the envelope, and
     * converts the per-item identifiers — every step that reads only the
     * bound request parameters, never the live request object.
     *
     * <p>
     * Shared by the synchronous handler and the generated asynchronous
     * override, which runs the persist off the request thread: the
     * preparation must complete on the request thread, the persist must
     * not depend on it.
     * </p>
     *
     * @param  body          The raw HTTP envelope body.
     * @param  contentType   The inbound {@code Content-Type} header, or
     *                       {@code null} when absent.
     * @param  preferHeaders The raw {@code Prefer:} header values, or
     *                       {@code null} when absent.
     * @param  queryParams   The bound bulk query parameters.
     * @return               The prepared, request-context-free state.
     */
    default PatchAllPreparation<I_ADAPTED> preparePatchAll(
        final byte[] body, @Nullable final String contentType, @Nullable final List<String> preferHeaders,
        final BulkQueryParams queryParams) {

        final BulkRequestContext context = resolveRequest(BulkOperation.PATCH_ALL, preferHeaders, queryParams);

        final PatchStrategy resolvedStrategy
            = getPatchContentTypeNegotiator().negotiate(contentType, getAllowedStrategies());

        final PatchAllEnvelope envelope
            = getBulkRequestParser().parsePatchEnvelope(body, getBodyDeserializer(), resolvedStrategy);

        final List<I_ADAPTED> typedTargetIds = convertTargetIds(envelope.targetIds());
        final BulkRequest<Patch> effectiveRequest
            = envelope.request().withEffectiveStrictHandling(context.preferences().strictHandling());

        return new PatchAllPreparation<>(effectiveRequest, typedTargetIds, context);
    }

    /**
     * Converts each raw envelope identifier to the typed
     * {@code I_ADAPTED} via {@link #getConversionService()}.
     *
     * @param  rawIds                The raw identifier values from
     *                               the envelope.
     * @return                       The typed identifiers, in the
     *                               same order.
     * @throws InvalidInputException When a value cannot be converted
     *                               to {@link #getIdAdaptedType()}.
     */
    private List<I_ADAPTED> convertTargetIds(final List<Object> rawIds) {

        final ConversionService conversionService = getConversionService();
        final Class<I_ADAPTED> idType = getIdAdaptedType();

        final List<I_ADAPTED> typed = new ArrayList<>(rawIds.size());

        for (int index = 0; index < rawIds.size(); index++) {

            final Object raw = rawIds.get(index);

            try {

                final I_ADAPTED converted = conversionService.convert(raw, idType);

                if (converted == null) {

                    throw new InvalidInputException(CONVERSION_FAILURE_PREFIX
                        + index
                        + CONVERSION_FAILURE_SUFFIX
                        + idType.getSimpleName()
                        + " (got null)");
                }
                typed.add(converted);
            } catch (final ConversionException cause) {

                throw new InvalidInputException(
                    CONVERSION_FAILURE_PREFIX + index + CONVERSION_FAILURE_SUFFIX + idType.getSimpleName(), cause);
            }
        }
        return typed;
    }

    /**
     * The request-context-free state {@link #preparePatchAll} resolves
     * on the request thread, ready to be persisted on or off it.
     *
     * @param  <I_ADAPTED> The adapted ID of type Comparable and
     *                     Serializable.
     * @param  request     The effective bulk-patch request.
     * @param  targetIds   The typed identifiers, parallel-indexed with
     *                     {@code request.items()}.
     * @param  context     The resolved preferences and effective limits.
     * @author             Malcolm Rozé
     * @since              0.9.0
     */
    record PatchAllPreparation<I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable>(
        BulkRequest<Patch> request, List<I_ADAPTED> targetIds, BulkRequestContext context) {

        /**
         * Defensively copies the target identifiers.
         *
         * @param request   the effective bulk-patch request.
         * @param targetIds the typed identifiers.
         * @param context   the resolved preferences and effective limits.
         */
        public PatchAllPreparation {

            targetIds = List.copyOf(targetIds);
        }
    }
}
