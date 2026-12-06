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
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Adapts a {@link PatchApplier} bound to one model type {@code D}
 * into one bound to a different model type {@code E}, bridging the
 * two through a forward / reverse converter pair.
 *
 * <p>
 * The framework's annotation processor binds the per-entity
 * {@code {Entity}PatchApplier} to the <em>domain</em> type so the
 * three apply paths reason about the application-layer model. A
 * persistence fragment that loads JPA <em>entity</em> rows
 * therefore cannot dispatch that applier directly. This adapter
 * closes the gap: each apply method converts the entity row to its
 * domain counterpart, delegates to the domain applier, and
 * converts the merged domain model back to a persistable entity —
 * the {@code rebuild} converter receives both the merged domain
 * model and the original entity row so it can carry the row's
 * identity (and version) onto the rebuilt entity, letting the
 * persistence context re-attach it by identity.
 * </p>
 *
 * <p>
 * {@link #asScalarAssignments(Patch)} is forwarded straight to the
 * delegate: a scalar assignment is keyed by the entity's mapped
 * attribute path and reads its value from the patch document, so it
 * is independent of which model type the applier targets.
 * </p>
 *
 * {@snippet :
 *
 * PatchApplier<CompanyEntity> bridged = MappingPatchApplier.bridge(PatchApplierHolder.forEntity(Company.class),
 *     entityMapper::toDomain, (merged, row) -> entityMapper.toEntity(merged).toBuilder().id(row.getId()).build());
 * }
 *
 * @param  <E> the entity model type this adapter exposes.
 * @param  <D> the domain model type the delegate targets.
 * @author     Malcolm Rozé
 * @see        PatchApplier
 * @see        PatchDispatcher
 * @since      0.9.0
 */
public final class MappingPatchApplier<E, D> implements PatchApplier<E> {

    /** The domain-bound applier this adapter delegates to. */
    private final PatchApplier<D> delegate;

    /** Converts an entity row to its domain counterpart. */
    private final Function<E, D> toDomain;

    /** Rebuilds a persistable entity from the merged domain model and the original row. */
    private final BiFunction<D, E, E> rebuild;

    private MappingPatchApplier(
        final PatchApplier<D> delegate, final Function<E, D> toDomain, final BiFunction<D, E, E> rebuild) {

        this.delegate = delegate;
        this.toDomain = toDomain;
        this.rebuild = rebuild;
    }

    /**
     * Creates an entity-bound applier backed by a domain-bound
     * delegate.
     *
     * @param  <E>      the entity model type.
     * @param  <D>      the domain model type.
     * @param  delegate the domain-bound applier; never {@code null}.
     * @param  toDomain converts an entity row to its domain
     *                  counterpart; never {@code null}.
     * @param  rebuild  rebuilds a persistable entity from the
     *                  merged domain model and the original row;
     *                  never {@code null}.
     * @return          an entity-bound adapter delegating to
     *                  {@code delegate}.
     */
    public static <E, D> MappingPatchApplier<E, D> bridge(
        final PatchApplier<D> delegate, final Function<E, D> toDomain, final BiFunction<D, E, E> rebuild) {

        Objects.requireNonNull(delegate, "delegate");
        Objects.requireNonNull(toDomain, "toDomain");
        Objects.requireNonNull(rebuild, "rebuild");
        return new MappingPatchApplier<>(delegate, toDomain, rebuild);
    }

    @Override
    public <P> E applyMergeDto(final E target, final P partial) {

        return rebuild.apply(delegate.applyMergeDto(toDomain.apply(target), partial), target);
    }

    @Override
    public E applyMergePatch(final E target, final MergePatch patch) {

        return rebuild.apply(delegate.applyMergePatch(toDomain.apply(target), patch), target);
    }

    @Override
    public E applyJsonPatch(final E target, final JsonPatch patch) {

        return rebuild.apply(delegate.applyJsonPatch(toDomain.apply(target), patch), target);
    }

    @Override
    public Optional<List<ScalarAssignment>> asScalarAssignments(final Patch patch) {

        return delegate.asScalarAssignments(patch);
    }
}
