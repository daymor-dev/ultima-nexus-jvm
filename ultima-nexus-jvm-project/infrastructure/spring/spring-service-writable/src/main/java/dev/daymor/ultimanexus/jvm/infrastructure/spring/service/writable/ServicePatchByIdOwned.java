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

import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Patches a row on an entity declaring row ownership, storing the result with an
 * owner the caller may write.
 *
 * <p>
 * A patch may touch the owner as easily as any other property, so the patched row
 * is decided the way a create is before it is stored: an owner the caller may not
 * write is refused rather than applied.
 * </p>
 *
 * {@snippet :
 *
 * Note patched = noteService.applyPatchById(id, patch, applier, snapshot -> true);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ServiceSaveOwned
 * @since      0.9.0
 */
@Transactional(readOnly = true)
public interface ServicePatchByIdOwned<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends ServicePatchById<I, M>, ServiceOwnedWrites<M> {

    @Override
    default M mergedPatch(
        final I id, final Patch patch, final PatchApplier<M> applier, final Predicate<VersionSnapshot> precondition) {

        return claimed(ServicePatchById.super.mergedPatch(id, patch, applier, precondition));
    }
}
