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

package dev.daymor.ultimanexus.jvm.annotation;

/**
 * Selects how a {@code PATCH} request body is interpreted.
 *
 * <p>
 * The framework recognises three wire-format strategies, each
 * paired with a distinct HTTP {@code Content-Type}. An entity opts
 * into one or more strategies via {@link Patch#allowed()}; the
 * controller picks the right strategy per request based on the
 * incoming {@code Content-Type} header.
 * </p>
 *
 * <p>
 * No single strategy is universally correct — the right choice
 * depends on the entity's domain shape. {@link #MERGE_DTO} is the
 * framework default because it requires no client tooling and
 * matches the historical behaviour. {@link #MERGE_PATCH} is the
 * right default for tree-shaped resources where {@code null} is
 * not a meaningful value. {@link #JSON_PATCH} is the right default
 * for resources with arrays, deeply nested fields, or mass
 * remediation flows.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @Patch  // bare — accepts only application/json (MERGE_DTO)
 * public record Company(@Nullable UUID id, String name) {}
 *
 * @GenerateStack
 * @Patch(allowed = {
 *     PatchStrategy.MERGE_DTO, PatchStrategy.MERGE_PATCH
 * })
 * public record Article(@Nullable UUID id, String title, @Nullable String draftBody) {}
 *
 * @GenerateStack
 * @Patch(PatchStrategy.JSON_PATCH)  // shorthand: auto-narrows allowed to {JSON_PATCH}
 * public record AuditLog(@Nullable UUID id, String message, List<String> tags) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Patch
 * @see    Patch#allowed()
 * @see    MergeNullSemantic
 * @since  0.9.0
 */
public enum PatchStrategy {

    /**
     * Partial-DTO merge. Wire format: {@code application/json}.
     *
     * <p>
     * The request body is deserialised into the same DTO shape as
     * the full update; fields with {@code null} values are treated
     * according to the entity's {@link MergeNullSemantic} policy
     * (default {@link MergeNullSemantic#IGNORE}). This is the
     * framework's historical behaviour and the default for every
     * entity that does not declare {@link Patch#allowed()}
     * explicitly.
     * </p>
     *
     * <p>
     * The "null paradox" applies under the default null semantic:
     * a client cannot distinguish "leave the field alone" from
     * "set the field to null" because both deserialise to
     * {@code null} in Java. Switch to {@link MergeNullSemantic#DELETE}
     * (RFC 7396 semantics over plain JSON) or {@link #MERGE_PATCH}
     * (true RFC 7396 wire format) to opt out of the paradox.
     * </p>
     */
    MERGE_DTO,

    /**
     * RFC 7396 JSON Merge Patch. Wire format:
     * {@code application/merge-patch+json}.
     *
     * <p>
     * The request body is a partial JSON document. A field set to
     * {@code null} is interpreted as "delete this field" (set the
     * column to NULL). A field that is omitted from the document is
     * interpreted as "leave this field alone". Arrays are replaced
     * wholesale — there is no element-wise patch operation.
     * </p>
     *
     * <p>
     * The trade-off is that {@code null} cannot be a meaningful
     * value: any entity whose domain admits {@code null} as a
     * stored state should pick {@link #JSON_PATCH} or use a
     * {@code JsonNullable<T>} DTO wrapper instead.
     * </p>
     */
    MERGE_PATCH,

    /**
     * RFC 6902 JSON Patch. Wire format:
     * {@code application/json-patch+json}.
     *
     * <p>
     * The request body is an ordered array of operations
     * ({@code add}, {@code remove}, {@code replace}, {@code move},
     * {@code copy}, {@code test}) targeting JSON Pointer paths
     * within the resource. The most powerful PATCH strategy: it
     * supports element-wise array manipulation, conditional updates
     * via {@code test}, and a self-describing audit-friendly wire
     * format (the request body literally is the change log).
     * </p>
     *
     * <p>
     * The cost is verbosity for trivial single-field updates and a
     * higher learning curve for casual clients. The framework's
     * generated {@code PatchApplier} provides compile-time-safe
     * JSON Pointer evaluation against the entity's known field
     * names, rejecting unknown paths at parse time when the entity
     * declares {@link PointerCheck#STRICT}.
     * </p>
     */
    JSON_PATCH
}
