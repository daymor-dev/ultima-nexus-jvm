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

/**
 * A rule a single-row write must satisfy that no declarative constraint can
 * express — typically one that reads other rows.
 *
 * <p>
 * Declare it as a bean typed with the entity's identifier and model, and every
 * generated blocking service for that entity consults it inside the write's
 * transaction, whatever transport the write came from: REST, messaging, gRPC,
 * GraphQL or the CLI. It runs before the framework's own existence and
 * precondition checks, so an attempt on a row that turns out not to exist is
 * refused by whichever check comes first. Throw to refuse; throwing
 * {@code DomainInvariantException} answers {@code 422 Unprocessable Content}
 * with the message as the problem detail. Several guards for one entity run in
 * their {@code @Order}; the first refusal wins.
 * </p>
 *
 * <p>
 * The reactive stack consults {@link ReactiveWriteGuard} instead, which may
 * read the store without blocking.
 * </p>
 *
 * {@snippet :
 * @Component
 * class PersonalTagNameGuard implements WriteGuard<UUID, TagEntity> {
 *
 *     @Override
 *     public void check(final WriteAttempt<UUID, TagEntity> attempt) {
 *
 *         if (attempt instanceof WriteAttempt.Create(TagEntity tag) && isShadowed(tag)) {
 *
 *             throw new DomainInvariantException("A shared tag already has the name " + tag.getName());
 *         }
 *     }
 * }
 * }
 *
 * @param  <I> the identifier type of the guarded entity.
 * @param  <M> the model type its service writes.
 * @author     Malcolm Rozé
 * @see        WriteAttempt
 * @see        ReactiveWriteGuard
 * @since      0.9.0
 */
@FunctionalInterface
public interface WriteGuard<I, M> {

    /**
     * Refuses the attempt by throwing, or returns to let it proceed.
     *
     * @param attempt the write about to be performed.
     */
    void check(WriteAttempt<I, M> attempt);
}
