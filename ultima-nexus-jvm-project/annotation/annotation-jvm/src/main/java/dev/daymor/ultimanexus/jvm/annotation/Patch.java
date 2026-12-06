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

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Configures the partial-update ({@code PATCH}) surface for the
 * generated CRUD endpoints.
 *
 * <p>
 * The framework recognises three wire-format strategies for PATCH
 * — partial-DTO merge ({@link PatchStrategy#MERGE_DTO}), RFC 7396
 * JSON Merge Patch ({@link PatchStrategy#MERGE_PATCH}), and RFC
 * 6902 JSON Patch ({@link PatchStrategy#JSON_PATCH}). Each is
 * paired with a distinct HTTP {@code Content-Type}; per-entity,
 * this annotation declares which strategies are accepted and
 * which is the default when the {@code Content-Type} is the bare
 * {@code application/json}.
 * </p>
 *
 * <p>
 * {@code @Patch} is opt-in: a {@code @GenerateStack} entity that
 * does not request {@link CrudOperation#PATCH_BY_ID} ignores the
 * annotation entirely. Once PATCH is requested, a bare
 * {@code @Patch} accepts all three strategies — partial-DTO
 * ({@code application/json}), RFC 7396 Merge Patch
 * ({@code application/merge-patch+json}), and RFC 6902 JSON
 * Patch ({@code application/json-patch+json}) — and applies RFC
 * 7396 deletion semantics on {@code null} under the partial-DTO
 * strategy. Narrow {@link #allowed()} per entity to refuse a
 * specific wire format.
 * </p>
 *
 * <p>
 * Bulk PATCH operations
 * ({@link BulkOperation#PATCH_ALL},
 * {@link BulkOperation#PATCH_FILTERED}) inherit the per-entity
 * strategy choice — the {@code @Bulk} annotation does not
 * duplicate the knob.
 * </p>
 *
 * {@snippet :
 * // Default — accepts all three strategies; null deletes (RFC 7396-aligned)
 * @GenerateStack
 * @Patch
 * public record Company(@Nullable UUID id, String name) {}
 *
 * // Shorthand — single-strategy declaration via the value() attribute
 * @GenerateStack
 * @Patch(PatchStrategy.JSON_PATCH)
 * public record AuditLog(@Nullable UUID id, String message, List<String> tags) {}
 *
 * // Broaden to accept MERGE_DTO + MERGE_PATCH (RFC 7396 wire format)
 * @GenerateStack
 * @Patch(allowed = {
 *     PatchStrategy.MERGE_DTO, PatchStrategy.MERGE_PATCH
 * })
 * public record Article(@Nullable UUID id, String title, @Nullable String draftBody) {}
 *
 * // Strict-typed: pair with JsonNullable<T> DTO fields and reject ambiguous nulls
 * @GenerateStack
 * @Patch(mergeNullSemantic = MergeNullSemantic.REJECT)
 * public record Account(@Nullable UUID id, String email, @Nullable String displayName) {}
 *
 * // JSON Patch lockdown: strict pointers, reject root-pointer ops, cap operations
 * @GenerateStack
 * @Patch(
 *     value = PatchStrategy.JSON_PATCH,
 *     rootPointer = RootPointerPolicy.REJECT,
 *     pointerCheck = PointerCheck.STRICT,
 *     maxOperationsPerRequest = 50)
 * public record AuditEvent(@Nullable UUID id, String actor, String action) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    PatchStrategy
 * @see    MergeNullSemantic
 * @see    PointerCheck
 * @see    RootPointerPolicy
 * @see    BulkOperation#PATCH_ALL
 * @see    BulkOperation#PATCH_FILTERED
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface Patch {

    /**
     * The strategy used when the request omits {@code Content-Type}
     * or sends the bare {@code application/json}.
     *
     * <p>
     * Doubles as the shorthand single-strategy declaration: writing
     * {@code @Patch(PatchStrategy.JSON_PATCH)} is equivalent to
     * {@code @Patch(value = PatchStrategy.JSON_PATCH, allowed =
     * {PatchStrategy.JSON_PATCH})} — the framework auto-narrows
     * {@link #allowed()} to the singleton when {@code allowed} is
     * left at its default and {@code value} is set explicitly.
     * </p>
     *
     * <p>
     * Defaults to {@link PatchStrategy#MERGE_DTO} — the wire
     * format used when a client sends bare {@code application/json}
     * without specifying which PATCH strategy it wants. The chosen
     * value must also appear in {@link #allowed()} (after any
     * auto-narrowing); otherwise the framework rejects the build
     * with an actionable error.
     * </p>
     *
     * @return the default strategy for ambiguous content-types
     */
    PatchStrategy value() default PatchStrategy.MERGE_DTO;

    /**
     * The whitelist of strategies the entity accepts.
     *
     * <p>
     * Requests whose {@code Content-Type} does not map to one of
     * the listed strategies receive HTTP 415 Unsupported Media
     * Type with an {@code application/problem+json} body naming
     * the accepted set. Defaults to all three strategies
     * ({@link PatchStrategy#MERGE_DTO},
     * {@link PatchStrategy#MERGE_PATCH},
     * {@link PatchStrategy#JSON_PATCH}) so a bare {@code @Patch}
     * accepts every standard wire format out of the box —
     * narrow the list per entity if a particular wire format is
     * undesirable for that resource.
     * </p>
     *
     * <p>
     * An empty {@code allowed} array is rejected at build time
     * with an actionable error — remove the annotation entirely
     * to disable PATCH, or list the strategies the entity should
     * accept.
     * </p>
     *
     * @return the accepted strategies
     */
    PatchStrategy[] allowed() default {
        PatchStrategy.MERGE_DTO, PatchStrategy.MERGE_PATCH, PatchStrategy.JSON_PATCH
    };

    /**
     * How the framework interprets {@code null} field values
     * under {@link PatchStrategy#MERGE_DTO}.
     *
     * <p>
     * Has no effect on {@link PatchStrategy#MERGE_PATCH} (always
     * RFC 7396 deletion semantics) or
     * {@link PatchStrategy#JSON_PATCH} (always operation-driven).
     * Defaults to {@link MergeNullSemantic#DELETE} so the DTO
     * wire format aligns with RFC 7396 (a {@code null} value
     * deletes the field). Override with
     * {@link MergeNullSemantic#IGNORE} to treat a {@code null}
     * field as "leave the stored value alone", or with
     * {@link MergeNullSemantic#REJECT} to refuse every
     * partial-update payload that contains a {@code null}.
     * </p>
     *
     * @return the per-entity null-semantic policy
     */
    MergeNullSemantic mergeNullSemantic() default MergeNullSemantic.DELETE;

    /**
     * How strictly the framework validates JSON Pointer paths in
     * incoming RFC 6902 operations.
     *
     * <p>
     * Has no effect on {@link PatchStrategy#MERGE_DTO} or
     * {@link PatchStrategy#MERGE_PATCH}. Defaults to
     * {@link PointerCheck#STRICT} — unknown paths fail at the
     * controller boundary with HTTP 400.
     * </p>
     *
     * @return the JSON Pointer validation policy
     */
    PointerCheck pointerCheck() default PointerCheck.STRICT;

    /**
     * How RFC 6902 operations addressing the root JSON Pointer
     * ({@code ""}) are handled.
     *
     * <p>
     * Applies only to {@link PatchStrategy#JSON_PATCH}. Defaults
     * to {@link RootPointerPolicy#MERGE}, which accepts the
     * operation and runs the entity's deep-merge logic against
     * the wire payload (RFC 6902 §4.3-conformant). Set
     * {@link RootPointerPolicy#REJECT} to reject every
     * root-pointer operation with HTTP 400 and a diagnostic
     * pointing the client to {@code PUT /entities/\{id}} for
     * whole-resource replacement.
     * </p>
     *
     * @return the root-pointer handling policy
     */
    RootPointerPolicy rootPointer() default RootPointerPolicy.MERGE;

    /**
     * The maximum number of {@link PatchStrategy#JSON_PATCH}
     * operations accepted in a single request.
     *
     * <p>
     * Requests exceeding the cap are rejected with HTTP 422 and
     * an {@code application/problem+json} body. A negative value
     * (the default) defers to the global
     * {@code ultima-nexus.patch.max-operations-per-request}
     * property (default {@code 1000}). Has no effect on
     * {@link PatchStrategy#MERGE_DTO} or
     * {@link PatchStrategy#MERGE_PATCH}.
     * </p>
     *
     * @return the per-request operation cap, or a negative value
     *         to inherit from runtime config
     */
    int maxOperationsPerRequest() default -1;

    /**
     * The maximum number of net new elements that a single
     * request may insert into element-collection fields.
     *
     * <p>
     * Defence-in-depth against pathological JSON Patch payloads
     * that build up a large array via thousands of {@code add}
     * operations targeting the same collection. Sum of inserts
     * minus removes per collection per request must stay below
     * this cap; requests exceeding it are rejected with HTTP 422
     * and an {@code application/problem+json} body. A negative
     * value (the default) defers to the global
     * {@code ultima-nexus.patch.max-array-growth-per-request}
     * property (default {@code 1000}). Has no effect on
     * {@link PatchStrategy#MERGE_DTO} or
     * {@link PatchStrategy#MERGE_PATCH} (their wholesale-replace
     * shape provides its own natural bound through the wire
     * payload size).
     * </p>
     *
     * @return the per-request element-collection growth cap, or a
     *         negative value to inherit from runtime config
     */
    int maxArrayGrowthPerRequest() default -1;
}
