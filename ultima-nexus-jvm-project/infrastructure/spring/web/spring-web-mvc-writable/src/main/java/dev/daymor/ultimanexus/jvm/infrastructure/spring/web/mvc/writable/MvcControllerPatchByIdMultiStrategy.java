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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.writable;

import java.io.Serializable;
import java.util.Set;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import dev.daymor.ultimanexus.jvm.adapter.input.writable.InputAdapterPatchById;
import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.MergeDtoPatchParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.PatchPayloadParser;

/**
 * Spring MVC controller interface for partially updating an entity
 * by its identifier under any of the three supported PATCH wire
 * formats.
 *
 * <p>
 * Implement this interface in a {@code @RestController} for every
 * PATCH-enabled entity — the single {@code @PatchMapping} endpoint
 * accepts {@code application/json},
 * {@code application/merge-patch+json}, and
 * {@code application/json-patch+json} simultaneously and dispatches
 * via {@link PatchPayloadParser}. The per-entity allow-list
 * declared by {@code @Patch(allowed = ...)} narrows the formats
 * the controller will actually accept; entities that only opt into
 * a single strategy still use this same controller surface — the
 * negotiator rejects unsupported {@code Content-Type} values
 * before the parser dispatch fires.
 * </p>
 *
 * <p>
 * The controller binds the raw HTTP body as {@code byte[]} (no
 * up-front {@code HttpMessageConverter} invocation) so the
 * strategy-typed parser can decide the deserialization shape. The
 * shared {@link PatchPayloadParser} façade — registered as a
 * singleton by {@code PatchAutoConfig} — owns the negotiator and
 * the two strategy-shared parsers (RFC 7396, RFC 6902); each
 * implementation supplies its own per-entity
 * {@link MergeDtoPatchParser} for the partial-DTO format because
 * that parser is parameterised by the entity's DTO type.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/items")
 * public class MyController implements MvcControllerPatchByIdMultiStrategy<UUID, Long, Item> {
 *
 *     private final PatchPayloadParser patchPayloadParser;
 *
 *     private final MergeDtoPatchParser<ItemPartialDto> mergeDtoParser;
 *
 *     private final InputAdapterPatchById<UUID, Long, Item, ResponseEntity<?>> adapter;
 *
 *     @Override
 *     public Set<PatchStrategy> getAllowedStrategies() {
 *
 *         return EnumSet.allOf(PatchStrategy.class);
 *     }
 *     // ... + accessors returning the façade, partial-DTO parser, adapter ...
 * }
 * }
 *
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and Serializable.
 * @param  <M>         The {@link Identifiable} model.
 * @author             Malcolm Rozé
 * @see                PatchPayloadParser
 * @since              0.9.0
 */
public interface MvcControllerPatchByIdMultiStrategy<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, M extends Identifiable<I_ADAPTED>> {

    /**
     * Returns the {@link PatchPayloadParser} façade used to resolve
     * the inbound {@code Content-Type}, validate it against
     * {@link #getAllowedStrategies()}, and dispatch to the matching
     * parser.
     *
     * @return The façade (never {@code null}).
     */
    PatchPayloadParser getPatchPayloadParser();

    /**
     * Returns the per-entity allow-list of accepted strategies —
     * typically derived from {@code @Patch(allowed = ...)} on the
     * source record.
     *
     * @return The allow-list (never empty).
     */
    Set<PatchStrategy> getAllowedStrategies();

    /**
     * Returns the per-entity partial-DTO parser, or {@code null}
     * when {@link PatchStrategy#MERGE_DTO} is not in
     * {@link #getAllowedStrategies()}.
     *
     * <p>
     * The partial-DTO parser is per-entity because it carries the
     * generic type of the entity's DTO; the two RFC 7396 / RFC
     * 6902 parsers are shared singletons held by
     * {@link #getPatchPayloadParser()}.
     * </p>
     *
     * @return The parser or {@code null}.
     */
    @Nullable
    MergeDtoPatchParser<?> getMergeDtoPatchParser();

    /**
     * Returns the input adapter that loads the persisted target,
     * dispatches the parsed {@link Patch} via the per-entity
     * applier, and persists the merged result.
     *
     * @return The input adapter (never {@code null}).
     */
    InputAdapterPatchById<I, I_ADAPTED, M, ResponseEntity<?>> getInputAdapterPatchById();

    /**
     * Builds the conditional-request precondition predicate from
     * inbound {@code If-Match} / {@code If-Unmodified-Since}
     * headers. The default implementation returns an
     * always-{@code true} predicate; controllers for entities that
     * want RFC 7232 conditional updates override this hook to
     * compare the loaded entity's {@code @Version} or
     * last-modified timestamp against the supplied bounds.
     *
     * @param  ifMatch           The raw {@code If-Match} header
     *                           value, or {@code null} when absent.
     * @param  ifUnmodifiedSince The raw {@code If-Unmodified-Since}
     *                           header value, or {@code null} when
     *                           absent.
     * @return                   A predicate evaluated against the
     *                           loaded entity inside the same
     *                           transaction as the patch dispatch.
     */
    default Predicate<VersionSnapshot> buildPrecondition(
        @Nullable final String ifMatch, @Nullable final String ifUnmodifiedSince) {

        return model -> true;
    }

    /**
     * Single PATCH endpoint accepting {@code application/json},
     * {@code application/merge-patch+json}, and
     * {@code application/json-patch+json}.
     *
     * @param  id                The ID of the model to partial update.
     * @param  body              The raw HTTP body (parsed per strategy).
     * @param  contentType       The inbound {@code Content-Type}
     *                           header (may be absent — falls back
     *                           to the configured default strategy).
     * @param  ifMatch           The inbound {@code If-Match} header
     *                           (RFC 7232 §3.1) — may be absent.
     * @param  ifUnmodifiedSince The inbound {@code If-Unmodified-Since}
     *                           header (RFC 7232 §3.4) — may be absent.
     * @return                   A {@link ResponseEntity} containing
     *                           the result of the partial update.
     */
    @PatchMapping(value = "/{id}", consumes = {
        MediaType.APPLICATION_JSON_VALUE, "application/merge-patch+json", "application/json-patch+json"
    })
    default ResponseEntity<?> patchById(
        @PathVariable("id") final I id, @RequestBody final byte[] body,
        @RequestHeader(value = HttpHeaders.CONTENT_TYPE, required = false) @Nullable final String contentType,
        @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) @Nullable final String ifMatch,
        @RequestHeader(value = HttpHeaders.IF_UNMODIFIED_SINCE, required = false)
        @Nullable final String ifUnmodifiedSince) {

        final Patch patch
            = getPatchPayloadParser().parse(contentType, body, getAllowedStrategies(), getMergeDtoPatchParser());

        return getInputAdapterPatchById().patchById(id, patch, buildPrecondition(ifMatch, ifUnmodifiedSince));
    }
}
