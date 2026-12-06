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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable;

import java.io.Serializable;
import java.util.Optional;
import java.util.Set;

import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * The compare-and-set write of an entity declaring row ownership, storing the
 * replacement with an owner the caller may write.
 *
 * <p>
 * The owned peer of {@link ServiceUpdateByIdIf}. The replacement carries a
 * whole row, owner included, so it is claimed for the caller exactly as an
 * owned update is — a model naming another owner is refused. Which rows the
 * caller may replace at all is decided below, in the store's conditional write:
 * the caller's writable scope joins the condition, so a row the caller may only
 * read, or not see at all, simply does not match.
 * </p>
 *
 * {@snippet :
 *
 * Optional<Playlist> renamed = playlistService.updateByIdIf(id, unlocked, playlist); // 403: another owner
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ServiceUpdateByIdOwned
 * @since      0.9.0
 */
@Transactional(readOnly = true)
public interface ServiceUpdateByIdIfOwned<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends ServiceUpdateByIdIf<I, M>, ServiceOwnedWrites<M> {

    @Override
    @Transactional
    default Optional<M> updateByIdIf(final I id, final FilterRequest expected, final M model) {

        return ServiceUpdateByIdIf.super.updateByIdIf(id, expected, claimed(model));
    }

    /**
     * Writes only the named fields of the model claimed for the caller.
     *
     * {@snippet :
     *
     * Optional<Note> renamed = noteService.updateFieldsByIdIf(id, unlocked, note, Set.of("title"));
     * }
     *
     * @param  id       The identifier of the row to change.
     * @param  expected What the stored row must still match.
     * @param  model    Carries the new values of the named fields.
     * @param  fields   The names of the properties to write.
     * @return          The row as written, or empty when no row of the caller's
     *                  matched.
     */
    @Override
    @Transactional
    default Optional<M> updateFieldsByIdIf(
        final I id, final FilterRequest expected, final M model, final Set<String> fields) {

        return ServiceUpdateByIdIf.super.updateFieldsByIdIf(id, expected, claimed(model), fields);
    }
}
