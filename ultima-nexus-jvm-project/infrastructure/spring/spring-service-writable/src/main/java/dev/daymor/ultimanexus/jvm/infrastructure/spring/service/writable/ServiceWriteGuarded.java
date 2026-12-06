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

import java.util.List;

import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteAttempt;
import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteGuard;

/**
 * Consults the entity's {@link WriteGuard} beans before a single-row write
 * reaches its output port.
 *
 * <p>
 * Mixed into every blocking write service, whose defaults call
 * {@link #checkWrite(WriteAttempt)} inside their own transaction, so a refusal
 * rolls back anything the write had already done. A generated service supplies
 * the guards declared for its entity; a hand-written one inherits none.
 * </p>
 *
 * {@snippet :
 * public class TagService implements ServiceSave<UUID, TagEntity> {
 *
 *     private final ObjectProvider<WriteGuard<UUID, TagEntity>> writeGuards;
 *
 *     @Override
 *     public List<WriteGuard<UUID, TagEntity>> getWriteGuards() {
 *
 *         return writeGuards.orderedStream().toList();
 *     }
 * }
 * }
 *
 * @param  <I> the identifier type of the written entity.
 * @param  <M> the model type the service writes.
 * @author     Malcolm Rozé
 * @see        WriteGuard
 * @since      0.9.0
 */
public interface ServiceWriteGuarded<I, M> {

    /**
     * Returns the guards to consult, in the order they run.
     *
     * @return the guards; empty when the entity declares none.
     */
    default List<WriteGuard<I, M>> getWriteGuards() {

        return List.of();
    }

    /**
     * Runs every guard against the attempt; the first to refuse throws.
     *
     * @param attempt the write about to be performed.
     */
    default void checkWrite(final WriteAttempt<I, M> attempt) {

        for (final WriteGuard<I, M> guard: getWriteGuards()) {

            guard.check(attempt);
        }
    }
}
