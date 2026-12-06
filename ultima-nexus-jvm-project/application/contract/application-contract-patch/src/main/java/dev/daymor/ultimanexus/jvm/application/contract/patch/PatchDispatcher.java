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

package dev.daymor.ultimanexus.jvm.application.contract.patch;

import java.util.Objects;

/**
 * Resolves a {@link Patch} carrier against a target model and the
 * model's per-entity {@link PatchApplier}, returning the merged
 * model.
 *
 * <p>
 * Centralises the sealed-type dispatch over {@link MergeDtoPatch} /
 * {@link MergePatch} / {@link JsonPatch} so callers — chiefly the
 * generated multi-strategy input adapters — do not need to inline
 * the same {@code switch} per entity. The dispatcher itself holds
 * no state; it is a pure function over its three arguments.
 * </p>
 *
 * {@snippet :
 *
 * Company merged = PatchDispatcher.dispatch(patch, currentCompany, companyPatchApplier);
 * }
 *
 * <p>
 * The {@link MergeDtoPatch} branch passes the wrapped partial
 * straight through to
 * {@link PatchApplier#applyMergeDto(Object, Object)}, whose partial
 * source type is independent of the domain type {@code M}. The
 * partial may therefore be the domain model itself or a dedicated
 * request record; the per-entity applier knows the concrete shape
 * at compile time.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    Patch
 * @see    PatchApplier
 * @since  0.9.0
 */
public final class PatchDispatcher {

    private PatchDispatcher() {

        // Not instantiable
    }

    /**
     * Dispatches the given {@link Patch} against the target model
     * and applier, returning the merged result.
     *
     * <p>
     * Selects the applier method by the runtime variant of
     * {@code patch}:
     * </p>
     * <ul>
     * <li>{@link MergeDtoPatch} → {@link PatchApplier#applyMergeDto(Object, Object)}</li>
     * <li>{@link MergePatch} → {@link PatchApplier#applyMergePatch(Object, MergePatch)}</li>
     * <li>{@link JsonPatch} → {@link PatchApplier#applyJsonPatch(Object, JsonPatch)}</li>
     * </ul>
     *
     * @param  <M>     the domain-model type.
     * @param  patch   the parsed patch carrier (never {@code null}).
     * @param  target  the existing model to merge into (never
     *                 {@code null}).
     * @param  applier the per-entity applier (never {@code null}).
     * @return         the merged model produced by the matching
     *                 {@code applyXxx} method.
     */
    public static <M> M dispatch(final Patch patch, final M target, final PatchApplier<M> applier) {

        Objects.requireNonNull(patch, "patch");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(applier, "applier");

        return switch (patch) {

            case MergeDtoPatch<?> dto -> applier.applyMergeDto(target, dto.partial());
            case MergePatch merge -> applier.applyMergePatch(target, merge);
            case JsonPatch json -> applier.applyJsonPatch(target, json);
        };
    }
}
