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

import java.util.List;
import java.util.Optional;

/**
 * SPI for applying any of the three {@link Patch} representations
 * to a domain model.
 *
 * <p>
 * One implementation per generated entity ({@code {Entity}PatchApplier})
 * is emitted by the framework's annotation processor; the
 * implementation knows the entity's field names, types, JPA
 * constraints, and
 * {@link dev.daymor.ultimanexus.jvm.annotation.MergeNullSemantic}
 * policy at compile time, so all three apply paths are
 * reflection-free.
 * </p>
 *
 * <p>
 * Service-layer code typically dispatches via a sealed
 * pattern-matching switch over {@link Patch} rather than calling
 * the methods individually:
 * </p>
 *
 * {@snippet :
 *
 * Company merged = switch (patch) {
 *
 *     case MergeDtoPatch<?> dto -> applier.applyMergeDto(target, dto.partial());
 *     case MergePatch merge -> applier.applyMergePatch(target, merge);
 *     case JsonPatch json -> applier.applyJsonPatch(target, json);
 * };
 * }
 *
 * <p>
 * Implementations may opt out of strategies the entity does not
 * accept (per
 * {@link dev.daymor.ultimanexus.jvm.annotation.Patch#allowed()})
 * by throwing
 * {@link UnsupportedOperationException} from the disallowed
 * methods. The framework's controller layer ensures only allowed
 * strategies reach the applier, so the exceptions function as a
 * defensive guard rather than a routine error path.
 * </p>
 *
 * <p>
 * Beyond the three apply methods, the SPI exposes
 * {@link #asScalarAssignments(Patch)} so a persistence adapter
 * can decide whether a patch is expressible as a single bulk
 * {@code UPDATE … SET … WHERE …} statement (the common case for
 * filtered-PATCH endpoints) or whether it must fall back to
 * loading and mutating each matching row. The generated
 * implementation answers this from the entity's compile-time
 * mapping; the interface's default conservatively returns an
 * empty {@code Optional}, so a hand-written applier that does not
 * override it simply opts every patch into the per-row path.
 * </p>
 *
 * @param  <M> the domain-model type this applier targets.
 * @author     Malcolm Rozé
 * @see        Patch
 * @see        MergeDtoPatch
 * @see        MergePatch
 * @see        JsonPatch
 * @see        ScalarAssignment
 * @since      0.9.0
 */
public interface PatchApplier<M> {

    /**
     * Applies a partial-DTO patch to the target model, returning
     * the merged result.
     *
     * <p>
     * Implementations honour the entity's
     * {@link dev.daymor.ultimanexus.jvm.annotation.MergeNullSemantic}
     * policy: under
     * {@link dev.daymor.ultimanexus.jvm.annotation.MergeNullSemantic#IGNORE}
     * (the default), {@code null} fields on the partial leave the
     * target unchanged; under
     * {@link dev.daymor.ultimanexus.jvm.annotation.MergeNullSemantic#DELETE},
     * they clear the corresponding target field; under
     * {@link dev.daymor.ultimanexus.jvm.annotation.MergeNullSemantic#REJECT},
     * a non-null target field paired with a null partial field
     * raises an exception.
     * </p>
     *
     * <p>
     * The partial source type {@code P} is decoupled from the domain
     * type {@code M} so a dedicated request record can carry the
     * partial state when the wire shape differs from the domain
     * model. When the two shapes coincide, {@code P} resolves to
     * {@code M} and the partial is the same model type as the target.
     * </p>
     *
     * @param  <P>     the partial source type carrying the fields to
     *                 merge.
     * @param  target  the existing model to merge into.
     * @param  partial the partially-populated source.
     * @return         a new model carrying the merged state.
     */
    <P> M applyMergeDto(M target, P partial);

    /**
     * Applies an RFC 7396 JSON Merge Patch to the target model,
     * returning the merged result.
     *
     * <p>
     * Walks {@link MergePatch#fields()} and dispatches per field —
     * a {@code null} value clears the corresponding target field
     * (the strict RFC 7396 semantic, regardless of the entity's
     * {@link dev.daymor.ultimanexus.jvm.annotation.MergeNullSemantic}
     * — which only governs
     * {@link MergeDtoPatch}). Nested objects are merged recursively;
     * arrays are replaced wholesale.
     * </p>
     *
     * @param  target the existing model to merge into.
     * @param  patch  the RFC 7396 patch.
     * @return        a new model carrying the merged state.
     */
    M applyMergePatch(M target, MergePatch patch);

    /**
     * Applies an RFC 6902 JSON Patch to the target model,
     * returning the modified result.
     *
     * <p>
     * Operations are applied in document order; the framework's
     * generated implementation evaluates each
     * {@link JsonPatchOperation} via a compile-time JSON Pointer
     * resolver over the entity's known fields, enforcing the
     * entity's
     * {@link dev.daymor.ultimanexus.jvm.annotation.PointerCheck}
     * policy on unknown paths. A failed
     * {@link JsonPatchOperation.Op#TEST} short-circuits the entire
     * patch.
     * </p>
     *
     * @param  target the existing model to modify.
     * @param  patch  the RFC 6902 patch.
     * @return        a new model carrying the result of the
     *                applied operations.
     */
    M applyJsonPatch(M target, JsonPatch patch);

    /**
     * Resolves the given patch to a flat list of
     * {@link ScalarAssignment} entries when it is expressible as
     * a single bulk {@code UPDATE … SET …} clause, or returns an
     * empty {@code Optional} when applying it requires loading
     * and mutating each matching row.
     *
     * <p>
     * A persistence adapter calls this on the per-entity applier
     * before executing a filtered-PATCH ({@code PATCH /entities?filter=…})
     * — a present result lets it emit one {@code UPDATE … WHERE …}
     * statement, an empty result tells it to fall back to
     * {@code findAll(filter)} + per-row apply + {@code saveAll}.
     * The result is present only when <em>every</em> change the
     * patch carries is a top-level scalar, an {@code @Embedded}
     * scalar, or a {@code *-to-one} association set by id (see
     * {@link AssignmentKind}); it is empty when the patch touches
     * a collection, a nested non-embedded object, a cascading
     * relationship, or — for an RFC 6902 patch — uses a
     * {@code move}, {@code copy}, or {@code test} operation, or
     * mixes SQL-expressible and row-relative operations in one
     * document.
     * </p>
     *
     * <p>
     * The default implementation returns {@code Optional.empty()}
     * unconditionally — a conservative choice that opts every
     * patch into the per-row path. The framework's generated
     * {@code {Entity}PatchApplier} overrides it with a
     * mapping-aware implementation; a hand-written applier may do
     * the same when it wants to enable single-statement filtered
     * PATCH for its entity.
     * </p>
     *
     * @param  patch the patch document to analyse; never
     *               {@code null}.
     * @return       a list of scalar assignments when the patch
     *               is SQL-expressible as a flat {@code SET}
     *               clause, otherwise {@code Optional.empty()}.
     */
    default Optional<List<ScalarAssignment>> asScalarAssignments(final Patch patch) {

        return Optional.empty();
    }
}
