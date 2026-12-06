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
import java.util.function.Predicate;

import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionedResult;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Replaces a row on an entity declaring row ownership, storing it with an owner
 * the caller may write.
 *
 * <p>
 * A replacement carries a whole row, owner included, so it has to be decided the
 * way a create is: without it a caller could move their row into somebody else's
 * scope, or clear the owner and publish it to everybody the shared rows reach.
 * Which rows the caller may replace at all is decided below, where the row is
 * addressed: a row outside the caller's writable scope is absent to the update.
 * </p>
 *
 * {@snippet :
 *
 * Note replaced = noteService.updateById(id, note); // 403 when note names another owner
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ServiceSaveOwned
 * @since      0.9.0
 */
@Transactional(readOnly = true)
public interface ServiceUpdateByIdOwned<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends ServiceUpdateById<I, M>, ServiceOwnedWrites<M> {

    @Override
    @Transactional
    default M updateById(final I id, final M model) {

        return ServiceUpdateById.super.updateById(id, claimed(model));
    }

    @Override
    @Transactional
    default M updateById(final I id, final M model, final Predicate<VersionSnapshot> precondition) {

        return ServiceUpdateById.super.updateById(id, claimed(model), precondition);
    }

    @Override
    @Transactional
    default VersionedResult<M> updateByIdVersioned(
        final I id, final M model, final Predicate<VersionSnapshot> precondition) {

        return ServiceUpdateById.super.updateByIdVersioned(id, claimed(model), precondition);
    }
}
