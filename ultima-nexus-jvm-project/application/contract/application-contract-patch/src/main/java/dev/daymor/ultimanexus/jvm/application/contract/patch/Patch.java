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

import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;

/**
 * Framework-agnostic representation of a partial-update document.
 *
 * <p>
 * {@code Patch} is sealed to permit exactly the three wire-format
 * strategies the framework supports —
 * {@link MergeDtoPatch} (partial-DTO merge over plain
 * {@code application/json}), {@link MergePatch} (RFC 7396 over
 * {@code application/merge-patch+json}), and {@link JsonPatch}
 * (RFC 6902 over {@code application/json-patch+json}). The web
 * layer parses an incoming HTTP body into one of these
 * representations, and a per-entity {@link PatchApplier} resolves
 * the chosen shape against the domain model.
 * </p>
 *
 * <p>
 * Each variant exposes its {@link #strategy()} so the service
 * layer can dispatch through {@link PatchApplier} via a single
 * {@code switch}, without instanceof gymnastics. The contract is
 * pure data — no runtime behaviour, no Spring or Jackson
 * dependencies — and lives entirely in the application layer.
 * </p>
 *
 * {@snippet :
 *
 * Patch patch = MergeDtoPatch.of(partialCompany);
 *
 * Company merged = switch (patch) {
 *
 *     case MergeDtoPatch<?> dto -> applier.applyMergeDto(target, dto.partial());
 *     case MergePatch merge -> applier.applyMergePatch(target, merge);
 *     case JsonPatch json -> applier.applyJsonPatch(target, json);
 * };
 * }
 *
 * @author Malcolm Rozé
 * @see    MergeDtoPatch
 * @see    MergePatch
 * @see    JsonPatch
 * @see    PatchApplier
 * @since  0.9.0
 */
public sealed interface Patch permits MergeDtoPatch, MergePatch, JsonPatch {

    /**
     * Returns the wire-format strategy this patch was parsed from.
     *
     * <p>
     * Lets the service layer dispatch to the correct
     * {@link PatchApplier} entry point without {@code instanceof}
     * checks. Exposed primarily for diagnostic and logging
     * purposes; pattern-matching switches over the sealed
     * hierarchy are the primary consumption pattern.
     * </p>
     *
     * @return the strategy backing this patch document.
     */
    PatchStrategy strategy();

    /**
     * Returns whether the patch carries no effective changes.
     *
     * <p>
     * Useful as a short-circuit at the service-layer entry point —
     * an empty patch can skip the load / apply / persist cycle
     * entirely and return the existing entity unchanged.
     * </p>
     *
     * @return {@code true} when the patch document carries no
     *         operations / fields.
     */
    boolean isEmpty();
}
