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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service;

import java.io.Serializable;
import java.util.concurrent.Flow;

import reactor.core.publisher.Flux;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteAttempt;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortSaveOwned;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Creates a row on an entity declaring row ownership, deciding the owner rather
 * than accepting one.
 *
 * <p>
 * The owner is stamped from the caller's own scope when the request named none, and
 * checked when it did. Both halves matter and for different reasons: without the
 * stamp an ordinary create stores an <em>unowned</em> row — readable by everybody
 * the shared rows reach — and without the check a caller can name somebody else and
 * file a row into a scope they cannot themselves read.
 * </p>
 *
 * <p>
 * The stamp is skipped for a caller permitted to write shared rows, because for them
 * an omitted owner plausibly means "shared" and stamping it would quietly make the
 * common row private to whoever created it. So the same empty field means "mine" to
 * a listener and "everyone's" to an administrator, which is the distinction
 * {@code sharedRoles} exists to draw.
 * </p>
 *
 * <p>
 * Refusing rather than rewriting a foreign owner is deliberate. A caller who asked
 * to store a row as another subject's asked for the wrong thing, and silently making
 * it theirs would answer {@code 201} for something other than what was requested.
 * The refusal is the same {@code RowOwnershipViolationException} that guards a write
 * to a shared row, so both arrive as {@code 403}.
 * </p>
 *
 * {@snippet :
 *
 * @Override
 * public Object ownerOf(final NoteEntity model) {
 *
 *     return model.getOwner();
 * }
 *
 * @Override
 * public NoteEntity withOwner(final NoteEntity model, final Object owner) {
 *
 *     return model.toBuilder().owner((String) owner).build();
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveServiceWriteByIdOwned
 * @since      0.9.0
 */
public interface ReactiveServiceSaveOwned<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends ReactiveServiceActingScope, ReactiveInputPortSaveOwned<I, M>, ReactiveServiceOwnedWrites<M>,
    ReactiveServiceWriteGuarded<I, M>, ReactiveServiceWritePreparation<I, M>, ReactiveServiceTransactional {

    /**
     * Stamps the owner, refuses a row the caller may not own, and saves.
     *
     * @param  scope The caller's resolved scope.
     * @param  model The model as the request supplied it.
     * @return       A publisher emitting the single saved model.
     */
    @Override
    default Flow.Publisher<M> save(final OwnershipScope scope, final M model) {

        // The output port, not save(model): the unscoped save resolves to the closed scope, which may
        // write nothing, so routing through it would refuse every create.
        final Flux<M> saved = claiming(scope, prepareCreate(model)).flatMapMany(owned -> ReactorFlow
            .toFlux(guarded(new WriteAttempt.Create<>(owned), () -> getReactiveOutputPortSave().save(owned))));

        return transactional(ReactorFlow.toFlow(saved));
    }

    /**
     * Saves as the acting system actor when there is one, else as before.
     */
    @Override
    default Flow.Publisher<M> save(final M model) {

        return asActor(scope -> save(scope, model), () -> ReactiveInputPortSaveOwned.super.save(model));
    }
}
