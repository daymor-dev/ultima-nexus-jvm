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

package dev.daymor.ultimanexus.jvm.processor.common;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.annotation.MergeNullSemantic;
import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.annotation.PointerCheck;
import dev.daymor.ultimanexus.jvm.annotation.RootPointerPolicy;

/**
 * Resolved per-entity PATCH configuration extracted from
 * {@code @Patch}.
 *
 * <p>
 * Captures the knobs the annotation exposes — the default
 * strategy when the request omits a discriminating
 * {@code Content-Type}, the allow-list of accepted strategies, the
 * null-semantic policy applied to partial-DTO merges, the
 * JSON-Pointer validation policy for RFC 6902 patches, the
 * root-pointer handling policy, and the per-request operation cap.
 * Generators consume this record to decide controller shape (single
 * vs multi-strategy), to emit the correct {@code MergeNullSemantic}
 * branch in the generated applier, to gate the root-pointer
 * dispatch arm, and to wire the runtime allow-list into the
 * controller bean.
 * </p>
 *
 * <p>
 * Resolved only when the entity requests
 * {@link dev.daymor.ultimanexus.jvm.annotation.CrudOperation#PATCH_BY_ID};
 * for entities that don't, callers fall back to the static
 * {@link #defaults()} record. Defaults: all three strategies
 * accepted ({@link PatchStrategy#MERGE_DTO},
 * {@link PatchStrategy#MERGE_PATCH},
 * {@link PatchStrategy#JSON_PATCH}) with
 * {@link PatchStrategy#MERGE_DTO} as the bare-{@code application/json}
 * fallback, RFC 7396 deletion semantics on {@code null}, strict
 * pointer checks, root-pointer {@code MERGE} dispatch, and
 * inheriting both runtime caps from the global
 * {@code ultima-nexus.patch.*} properties.
 * </p>
 *
 * {@snippet :
 *
 * PatchInfo bare = PatchInfo.defaults();
 *
 * PatchInfo multi
 *     = new PatchInfo(PatchStrategy.MERGE_DTO, EnumSet.of(PatchStrategy.MERGE_DTO, PatchStrategy.JSON_PATCH),
 *         MergeNullSemantic.DELETE, PointerCheck.STRICT, RootPointerPolicy.MERGE, -1, -1);
 *
 * boolean needsMultiStrategy = multi.allowed().size() > 1;
 * }
 *
 * @param  defaultStrategy          the strategy used when the
 *                                  request omits {@code Content-Type}
 *                                  or sends bare
 *                                  {@code application/json}.
 * @param  allowed                  the immutable set of strategies
 *                                  the entity accepts; never empty
 *                                  and always contains
 *                                  {@code defaultStrategy}.
 * @param  mergeNullSemantic        the null-semantic policy for
 *                                  {@link PatchStrategy#MERGE_DTO}.
 * @param  pointerCheck             the JSON-Pointer validation
 *                                  policy for
 *                                  {@link PatchStrategy#JSON_PATCH}.
 * @param  rootPointer              the handling policy for
 *                                  {@link PatchStrategy#JSON_PATCH}
 *                                  operations addressing the root
 *                                  JSON Pointer ({@code ""}).
 * @param  maxOperationsPerRequest  the per-request RFC 6902
 *                                  operation cap; a negative
 *                                  value defers to the global
 *                                  runtime property.
 * @param  maxArrayGrowthPerRequest the per-request net new
 *                                  element-collection growth
 *                                  cap; a negative value defers
 *                                  to the global runtime
 *                                  property.
 * @author                          Malcolm Rozé
 * @see                             dev.daymor.ultimanexus.jvm.annotation.Patch
 * @since                           0.9.0
 */
public record PatchInfo(
    PatchStrategy defaultStrategy, Set<PatchStrategy> allowed, MergeNullSemantic mergeNullSemantic,
    PointerCheck pointerCheck, RootPointerPolicy rootPointer, int maxOperationsPerRequest,
    int maxArrayGrowthPerRequest) {

    /** The shared bare-annotation default returned by {@link #defaults()}. */
    private static final PatchInfo DEFAULTS = new PatchInfo(PatchStrategy.MERGE_DTO,
        EnumSet.of(PatchStrategy.MERGE_DTO, PatchStrategy.MERGE_PATCH, PatchStrategy.JSON_PATCH),
        MergeNullSemantic.DELETE, PointerCheck.STRICT, RootPointerPolicy.MERGE, -1, -1);

    /**
     * Canonical constructor performing null-validation, defensive
     * copying of the allow-list (preserving enum-set membership
     * checks), and the cross-attribute invariant
     * {@code allowed.contains(defaultStrategy)}.
     */
    public PatchInfo {

        Objects.requireNonNull(defaultStrategy, "defaultStrategy");
        Objects.requireNonNull(allowed, "allowed");
        Objects.requireNonNull(mergeNullSemantic, "mergeNullSemantic");
        Objects.requireNonNull(pointerCheck, "pointerCheck");
        Objects.requireNonNull(rootPointer, "rootPointer");

        if (allowed.isEmpty()) {

            throw new IllegalArgumentException("allowed must not be empty");
        }

        if (!allowed.contains(defaultStrategy)) {

            throw new IllegalArgumentException(
                "defaultStrategy " + defaultStrategy + " must appear in allowed " + allowed);
        }
        allowed = Collections.unmodifiableSet(EnumSet.copyOf(allowed));
    }

    /**
     * Returns the framework's bare-annotation default
     * configuration — all three strategies accepted
     * ({@link PatchStrategy#MERGE_DTO},
     * {@link PatchStrategy#MERGE_PATCH},
     * {@link PatchStrategy#JSON_PATCH}) with
     * {@link PatchStrategy#MERGE_DTO} as the bare-{@code application/json}
     * fallback, RFC 7396 deletion semantics on {@code null},
     * strict pointer checks, root-pointer {@code MERGE} dispatch,
     * and inheriting the global runtime caps.
     *
     * <p>
     * Used by the processor whenever an entity declares
     * {@code @GenerateStack} with {@code PATCH_BY_ID} but no
     * explicit {@code @Patch}, OR when the operation set excludes
     * {@code PATCH_BY_ID} (in which case {@code @Patch} is ignored).
     * </p>
     *
     * @return the shared default {@code PatchInfo}.
     */
    public static PatchInfo defaults() {

        return DEFAULTS;
    }
}
