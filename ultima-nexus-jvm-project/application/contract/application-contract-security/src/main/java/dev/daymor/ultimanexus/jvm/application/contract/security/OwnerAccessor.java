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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

/**
 * Reads and replaces the owner an owned model carries.
 *
 * <p>
 * The owner property is known when the code is generated, so a generated service
 * implements this through the model's own accessor and builder rather than
 * reflectively: a wrong property is then a compile error instead of a failure on
 * the first write. Every write of an owned row — create, replace and patch — asks
 * it, so the three cannot disagree about whose row is being stored.
 * </p>
 *
 * <p>
 * {@link #claimFor(OwnershipScope, Object)} is that decision: the row carries the
 * caller's own owner when it named none — see {@link OwnershipScope#ownerFor(Object)}
 * for why the same empty field means "mine" to one caller and "shared" to another —
 * and a row naming an owner the caller may not write is refused. A foreign owner is
 * refused rather than rewritten: silently making the row the caller's own would
 * succeed at something other than what was asked.
 * </p>
 *
 * {@snippet :
 *
 * @Override
 * public Object ownerOf(PlaylistEntity model) {
 *
 *     return model.getOwner();
 * }
 *
 * @Override
 * public PlaylistEntity withOwner(PlaylistEntity model, Object owner) {
 *
 *     return model.toBuilder().owner((String) owner).build();
 * }
 * }
 *
 * @param  <M> The owned model type.
 * @author     Malcolm Rozé
 * @see        OwnershipScope#ownerFor(Object)
 * @since      0.9.0
 */
public interface OwnerAccessor<M> {

    /**
     * Returns the owner the model carries.
     *
     * @param  model the model.
     * @return       its owner, {@code null} for a shared row.
     */
    @Nullable
    Object ownerOf(M model);

    /**
     * Returns the model carrying another owner.
     *
     * @param  model the model.
     * @param  owner the owner to carry.
     * @return       the model with that owner.
     */
    M withOwner(M model, Object owner);

    /**
     * Returns the model as the caller may store it.
     *
     * {@snippet :
     *
     * PlaylistEntity stored
     *     = accessor.claimFor(scope, model).orElseThrow(() -> new RowOwnershipViolationException("Playlist"));
     * }
     *
     * @param  scope the caller's resolved scope.
     * @param  model the model as the request supplied it.
     * @return       the model carrying the caller's own owner when it named none,
     *               the model unchanged when its owner is writable, or empty when
     *               the caller may not store a row with that owner.
     */
    default Optional<M> claimFor(final OwnershipScope scope, final M model) {

        final Object requested = ownerOf(model);
        final Object owner = scope.ownerFor(requested);

        if (!scope.permitsWrite(owner)) {

            return Optional.empty();
        }

        if (owner == null || Objects.equals(owner, requested)) {

            return Optional.of(model);
        }

        return Optional.of(withOwner(model, owner));
    }
}
