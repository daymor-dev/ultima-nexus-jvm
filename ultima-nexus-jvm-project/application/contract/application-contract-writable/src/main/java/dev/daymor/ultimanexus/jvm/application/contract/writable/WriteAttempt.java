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

package dev.daymor.ultimanexus.jvm.application.contract.writable;

import java.util.Objects;

/**
 * One single-row write a generated service is about to perform, as a
 * {@link WriteGuard} or {@link ReactiveWriteGuard} sees it.
 *
 * <p>
 * A guard receives the attempt inside the write's transaction, before the row
 * reaches the store, and refuses it by throwing — or, reactively, by signalling —
 * an exception the transports already translate, typically
 * {@code DomainInvariantException} (answered {@code 422 Unprocessable Content}).
 * Sealed, so a guard can switch over it exhaustively and the compiler names any
 * kind of write added later.
 * </p>
 *
 * {@snippet :
 * switch (attempt) {
 *
 *     case WriteAttempt.Create(TagEntity tag) -> refuseDuplicate(tag);
 *     case WriteAttempt.Update(TagEntity tag) -> refuseDuplicate(tag);
 *     case WriteAttempt.Delete<UUID, TagEntity> _ -> {
 *
 *         // deleting a tag is always allowed
 *     }
 * }
 * }
 *
 * @param  <I> the identifier type of the written entity.
 * @param  <M> the model type the service writes.
 * @author     Malcolm Rozé
 * @see        WriteGuard
 * @see        ReactiveWriteGuard
 * @since      0.9.0
 */
public sealed interface WriteAttempt<I, M> {

    /**
     * A new row, as it will be stored — ownership already stamped when the
     * entity is owned.
     *
     * @param  <I>   the identifier type of the written entity.
     * @param  <M>   the model type the service writes.
     * @param  model the row about to be inserted.
     * @author       Malcolm Rozé
     * @since        0.9.0
     */
    record Create<I, M>(M model) implements WriteAttempt<I, M> {

        /**
         * Canonical constructor rejecting a {@code null} model.
         *
         * @param model the row about to be inserted.
         */
        public Create {

            Objects.requireNonNull(model);
        }
    }

    /**
     * A replacement of an existing row, as it will be stored — the whole row
     * after a patch is merged, not the patch.
     *
     * @param  <I>   the identifier type of the written entity.
     * @param  <M>   the model type the service writes.
     * @param  model the row about to replace the stored one; it carries its identifier.
     * @author       Malcolm Rozé
     * @since        0.9.0
     */
    record Update<I, M>(M model) implements WriteAttempt<I, M> {

        /**
         * Canonical constructor rejecting a {@code null} model.
         *
         * @param model the row about to replace the stored one.
         */
        public Update {

            Objects.requireNonNull(model);
        }
    }

    /**
     * A removal of the row with the given identifier.
     *
     * @param  <I> the identifier type of the written entity.
     * @param  <M> the model type the service writes.
     * @param  id  the identifier of the row about to be deleted.
     * @author     Malcolm Rozé
     * @since      0.9.0
     */
    record Delete<I, M>(I id) implements WriteAttempt<I, M> {

        /**
         * Canonical constructor rejecting a {@code null} identifier.
         *
         * @param id the identifier of the row about to be deleted.
         */
        public Delete {

            Objects.requireNonNull(id, "id");
        }
    }
}
