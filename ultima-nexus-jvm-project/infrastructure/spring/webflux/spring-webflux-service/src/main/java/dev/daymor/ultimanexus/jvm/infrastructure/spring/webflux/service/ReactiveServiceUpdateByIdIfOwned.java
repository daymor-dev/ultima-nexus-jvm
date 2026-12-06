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
import java.util.Set;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteAttempt;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortExistsById;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortUpdateByIdIf;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortUpdateByIdIf;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortUpdateByIdIfOwned;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Reactive Spring service interface for the compare-and-set write of an owned
 * entity, narrowed to the rows the caller may change.
 *
 * <p>
 * The owned peer of {@link ReactiveServiceUpdateByIdIf}. The replacement is
 * claimed for the caller exactly as an owned update is — a model naming another
 * owner is refused — and the writable part of the caller's scope joins the
 * condition in the store's statement, so a row the caller may only read, or not
 * see at all, never matches.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Playlist> renamed = playlistService.updateByIdIf(scope, id, unlocked, playlist);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveServiceWriteByIdOwned
 * @since      0.9.0
 */
public interface ReactiveServiceUpdateByIdIfOwned<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>>
    extends ReactiveServiceActingScope, ReactiveInputPortUpdateByIdIf<I, M>, ReactiveInputPortExistsById<I>,
    ReactiveServiceOwnedWrites<M>, ReactiveServiceWriteGuarded<I, M>, ReactiveServiceWritePreparation<I, M>,
    ReactiveServiceTransactional {

    /**
     * Gets the owned reactive output port performing the conditional write.
     *
     * @return The owned reactive output port.
     */
    ReactiveOutputPortUpdateByIdIfOwned<I, M> getReactiveOutputPortUpdateByIdIfOwned();

    @Override
    default ReactiveOutputPortUpdateByIdIf<I, M> getReactiveOutputPortUpdateByIdIf() {

        return getReactiveOutputPortUpdateByIdIfOwned();
    }

    @Override
    default Flow.Publisher<M> updateByIdIf(
        final OwnershipScope scope, final I id, final FilterRequest expected, final M model) {

        final Flow.Publisher<M> replace = withPreparedUpdate(id, model,
            prepared -> ReactorFlow.toFlow(claiming(scope, prepared).flatMapMany(owned -> ReactorFlow.toFlux(guarded(
                new WriteAttempt.Update<>(owned),
                () -> getReactiveOutputPortUpdateByIdIfOwned().updateByIdIf(scope.writable(), id, expected, owned))))));

        return transactional(ReactorFlow.toFlow(ReactorFlow.toFlux(replace)
            .onErrorResume(InvalidInputException.class,
                refused -> ReactiveReplaceVisibility.refusedOrAbsent(existsById(scope, id), refused))));
    }

    /**
     * Updates conditionally as the acting system actor when there is one, else as before.
     */
    @Override
    default Flow.Publisher<M> updateByIdIf(final I id, final FilterRequest expected, final M model) {

        return asActor(scope -> updateByIdIf(scope, id, expected, model),
            () -> ReactorFlow.toFlow(ReactiveReplaceVisibility.checked(id, model, () -> existsById(id),
                () -> ReactiveInputPortUpdateByIdIf.super.updateByIdIf(id, expected, model))));
    }

    /**
     * Writes only the named fields of the model claimed for the caller, while
     * the row matches and lies within the caller's writable scope.
     *
     * {@snippet :
     *
     * Flow.Publisher<Note> renamed = noteService.updateFieldsByIdIf(scope, id, unlocked, note, Set.of("title"));
     * }
     *
     * @param  scope    The caller's scope.
     * @param  id       The identifier of the row to change.
     * @param  expected What the stored row must still match.
     * @param  model    Carries the new values of the named fields.
     * @param  fields   The names of the properties to write.
     * @return          A publisher emitting the row as written, or completing empty when no row in scope matched.
     */
    @Override
    default Flow.Publisher<M> updateFieldsByIdIf(
        final OwnershipScope scope, final I id, final FilterRequest expected, final M model, final Set<String> fields) {

        return withWritableFields(fields,
            () -> transactional(ReactorFlow.toFlow(claiming(scope, model).flatMapMany(owned -> ReactorFlow
                .toFlux(guarded(new WriteAttempt.Update<>(owned), () -> getReactiveOutputPortUpdateByIdIfOwned()
                    .updateFieldsByIdIf(scope.writable(), id, expected, owned, fields)))))));
    }

    @Override
    default Flow.Publisher<M> updateFieldsByIdIf(
        final I id, final FilterRequest expected, final M model, final Set<String> fields) {

        return asActor(scope -> updateFieldsByIdIf(scope, id, expected, model, fields),
            () -> ReactiveInputPortUpdateByIdIf.super.updateFieldsByIdIf(id, expected, model, fields));
    }
}
