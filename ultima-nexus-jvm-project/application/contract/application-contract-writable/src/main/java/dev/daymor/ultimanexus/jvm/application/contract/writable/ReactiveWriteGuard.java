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

import java.util.concurrent.Flow;

/**
 * The non-blocking peer of {@link WriteGuard}, consulted by the generated
 * reactive services.
 *
 * <p>
 * The returned publisher completes empty to let the write proceed, or signals an
 * error to refuse it — {@code DomainInvariantException} answers
 * {@code 422 Unprocessable Content}. It is subscribed inside the write's
 * transaction and on the same reactive chain, so the store reads it performs
 * through the framework's reactive ports see the rows the write is about to
 * change. Several guards for one entity run one after the other in their
 * {@code @Order}; the first error wins.
 * </p>
 *
 * {@snippet :
 * @Component
 * class PersonalTagNameGuard implements ReactiveWriteGuard<UUID, TagEntity> {
 *
 *     @Override
 *     public Flow.Publisher<Void> check(final WriteAttempt<UUID, TagEntity> attempt) {
 *
 *         if (!(attempt instanceof WriteAttempt.Create(TagEntity tag))) {
 *
 *             return ReactorFlow.toFlow(Mono.empty());
 *         }
 *         return ReactorFlow.toFlow(sharedNameExists(tag.getName()).flatMap(taken -> taken
 *             ? Mono.error(new DomainInvariantException("A shared tag already has that name")) : Mono.empty()));
 *     }
 * }
 * }
 *
 * @param  <I> the identifier type of the guarded entity.
 * @param  <M> the model type its service writes.
 * @author     Malcolm Rozé
 * @see        WriteAttempt
 * @see        WriteGuard
 * @since      0.9.0
 */
@FunctionalInterface
public interface ReactiveWriteGuard<I, M> {

    /**
     * Returns a publisher that completes empty to allow the attempt, or errors to
     * refuse it.
     *
     * @param  attempt the write about to be performed.
     * @return         the decision, as a publisher of no values.
     */
    Flow.Publisher<Void> check(WriteAttempt<I, M> attempt);
}
