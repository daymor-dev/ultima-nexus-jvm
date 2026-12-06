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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch;

import java.util.Objects;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;

/**
 * Façade that bundles the {@link PatchContentTypeNegotiator} with
 * the two strategy-shared parsers ({@link MergePatchParser} for
 * RFC 7396, {@link JsonPatchParser} for RFC 6902) into a single
 * collaborator that resolves the inbound {@code Content-Type} to a
 * {@link PatchStrategy}, validates it against the per-resource
 * allow-list, and delegates to the right parser.
 *
 * <p>
 * The partial-DTO parser ({@link MergeDtoPatchParser}) is
 * deliberately not held by the façade because it is parameterised
 * by the per-entity DTO type — each generated controller injects
 * its own typed instance and passes it through
 * {@link #parse(String, byte[], Set, MergeDtoPatchParser)} when the
 * resolved strategy is {@link PatchStrategy#MERGE_DTO}. This keeps
 * the façade a singleton bean while the per-entity parser stays
 * generically typed.
 * </p>
 *
 * <p>
 * The generated multi-strategy controller injects this façade and
 * its per-entity {@code MergeDtoPatchParser} — a 2-dependency
 * surface that replaces the previous 4-dependency surface
 * (negotiator + 3 parsers) and centralises the dispatch switch in
 * one infrastructure file rather than emitting it into every
 * generated controller.
 * </p>
 *
 * {@snippet :
 *
 * PatchPayloadParser facade = new PatchPayloadParser(negotiator, mergePatchParser, jsonPatchParser);
 *
 * MergeDtoPatchParser<CompanyPartialDto> dtoParser = ...;
 * Patch patch = facade.parse("application/merge-patch+json", httpBody,
 *     EnumSet.of(PatchStrategy.MERGE_DTO, PatchStrategy.MERGE_PATCH), dtoParser);
 * }
 *
 * @author Malcolm Rozé
 * @see    PatchContentTypeNegotiator
 * @see    MergeDtoPatchParser
 * @since  0.9.0
 */
public final class PatchPayloadParser {

    /** Resolves the inbound Content-Type to a {@link PatchStrategy} and enforces the per-resource allow-list. */
    private final PatchContentTypeNegotiator negotiator;

    /** RFC 7396 parser — shared singleton across all entities. */
    private final MergePatchParser mergePatchParser;

    /** RFC 6902 parser — shared singleton across all entities. */
    private final JsonPatchParser jsonPatchParser;

    /**
     * Creates the façade backed by the supplied collaborators.
     *
     * @param negotiator       Resolves the inbound Content-Type to
     *                         a {@link PatchStrategy} and enforces
     *                         the per-resource allow-list.
     * @param mergePatchParser RFC 7396 parser — shared singleton
     *                         across all entities.
     * @param jsonPatchParser  RFC 6902 parser — shared singleton
     *                         across all entities.
     */
    public PatchPayloadParser(
        final PatchContentTypeNegotiator negotiator, final MergePatchParser mergePatchParser,
        final JsonPatchParser jsonPatchParser) {

        this.negotiator = Objects.requireNonNull(negotiator, "negotiator");
        this.mergePatchParser = Objects.requireNonNull(mergePatchParser, "mergePatchParser");
        this.jsonPatchParser = Objects.requireNonNull(jsonPatchParser, "jsonPatchParser");
    }

    /**
     * Resolves the {@code Content-Type} header to a
     * {@link PatchStrategy}, validates it against the per-resource
     * allow-list, and parses the raw body via the matching parser.
     *
     * @param  contentTypeHeader The raw {@code Content-Type} header
     *                           value, or {@code null} when the
     *                           request omitted it.
     * @param  body              The raw HTTP body bytes.
     * @param  allowed           The per-resource allow-list of
     *                           accepted strategies (must be
     *                           non-empty).
     * @param  mergeDtoParser    The per-entity partial-DTO parser,
     *                           required when
     *                           {@link PatchStrategy#MERGE_DTO} is
     *                           in {@code allowed}; may be
     *                           {@code null} for resources that do
     *                           not accept the partial-DTO format.
     * @return                   The parsed {@link Patch}.
     */
    public Patch parse(
        @Nullable final String contentTypeHeader, final byte[] body, final Set<PatchStrategy> allowed,
        @Nullable final MergeDtoPatchParser<?> mergeDtoParser) {

        final PatchStrategy strategy = negotiator.negotiate(contentTypeHeader, allowed);

        return switch (strategy) {

            case MERGE_DTO -> requireParser(mergeDtoParser, strategy).parse(body);
            case MERGE_PATCH -> mergePatchParser.parse(body);
            case JSON_PATCH -> jsonPatchParser.parse(body);
        };
    }

    private static <P> P requireParser(@Nullable final P parser, final PatchStrategy strategy) {

        if (parser == null) {

            throw new IllegalStateException(
                "No parser wired for allowed strategy " + strategy + " — controller misconfigured");
        }

        return parser;
    }
}
