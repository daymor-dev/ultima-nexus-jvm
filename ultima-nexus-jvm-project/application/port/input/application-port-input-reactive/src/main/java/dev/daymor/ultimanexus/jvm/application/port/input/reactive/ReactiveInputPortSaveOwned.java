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

package dev.daymor.ultimanexus.jvm.application.port.input.reactive;

import java.io.Serializable;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive input port for persisting a row whose owner the caller does not get to
 * choose.
 *
 * <p>
 * Narrowing reads is only half of row ownership. A caller who cannot <em>see</em>
 * another subject's rows can still <em>create</em> one in their scope, by naming
 * them as the owner — the row is then invisible to its creator and unexplained to
 * the person it was filed under. Omitting the owner is the same hole pointed the
 * other way: an unowned row is the shared one, readable by everybody the role
 * matrix admits, so a caller could publish to all of them by leaving a field out.
 * </p>
 *
 * <p>
 * Extends the unowned port so an untaught call site keeps compiling and resolves
 * to the inherited unscoped {@code save} — the same discipline the owned read
 * ports follow. A generated service for an owned entity implements this one, and
 * the scope arrives as an argument rather than as ambient state, because the
 * {@code Flow} boundary below discards a reactive context.
 * </p>
 *
 * {@snippet :
 *
 * @Override
 * public Flow.Publisher<Item> save(final OwnershipScope scope, final Item model) {
 *
 *     if (!scope.permitsWrite(scope.ownerFor(model.owner()))) {
 *
 *         throw new RowOwnershipViolationException("Item");
 *     }
 *     return outputPort.save(model);
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortSave
 * @since      0.9.0
 */
public interface ReactiveInputPortSaveOwned<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends ReactiveInputPortSave<I, M> {

    /**
     * Saves the model as a row the caller is allowed to own.
     *
     * @param  scope The caller's resolved scope.
     * @param  model The {@link Identifiable} to save.
     * @return       A publisher emitting the single saved model, or signalling a
     *               refusal when the caller may not store a row with that owner.
     */
    Flow.Publisher<M> save(OwnershipScope scope, M model);
}
