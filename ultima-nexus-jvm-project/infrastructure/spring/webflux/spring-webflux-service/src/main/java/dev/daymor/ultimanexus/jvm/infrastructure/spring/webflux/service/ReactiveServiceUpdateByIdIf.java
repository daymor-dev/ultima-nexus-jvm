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
import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteAttempt;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortExistsById;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortUpdateByIdIf;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Reactive Spring service interface for the compare-and-set write, extending
 * {@link ReactiveInputPortUpdateByIdIf}.
 *
 * <p>
 * The write goes through the same steps as a full replacement: the server-owned
 * values are prepared first (a {@code @StateMachine} entity keeps its stored
 * state, so its state still changes only through its transitions), every
 * registered write guard sees it as an update, and it runs in the service's own
 * transaction. Only the store's statement differs: it carries the condition, so
 * a caller that lost the race gets an empty publisher instead of overwriting the
 * winner's row.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class TokenService implements ReactiveServiceUpdateByIdIf<UUID, Token> {
 *
 *     @Override
 *     public ReactiveOutputPortUpdateByIdIf<UUID, Token> getReactiveOutputPortUpdateByIdIf() {
 *
 *         return outputPort;
 *     }
 *
 *     @Override
 *     public ReactiveWriteTransaction getWriteTransaction() {
 *
 *         return writeTransaction;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveServiceUpdateById
 * @since      0.9.0
 */
public interface ReactiveServiceUpdateByIdIf<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends ReactiveInputPortUpdateByIdIf<I, M>, ReactiveInputPortExistsById<I>, ReactiveServiceWriteGuarded<I, M>,
    ReactiveServiceWritePreparation<I, M>, ReactiveServiceTransactional {

    @Override
    default Flow.Publisher<M> updateByIdIf(final I id, final FilterRequest expected, final M model) {

        final Flow.Publisher<M> replace
            = withPreparedUpdate(id, model, prepared -> guarded(new WriteAttempt.Update<>(prepared),
                () -> ReactiveInputPortUpdateByIdIf.super.updateByIdIf(id, expected, prepared)));

        return transactional(ReactorFlow.toFlow(ReactorFlow.toFlux(replace)
            .onErrorResume(InvalidInputException.class,
                refused -> ReactiveReplaceVisibility.refusedOrAbsent(existsById(id), refused))));
    }

    /**
     * Writes only the named fields while the row matches, after refusing a
     * selection naming a server-owned property and consulting the write guards.
     *
     * <p>
     * The guards see the model the caller built as an update. The replacement
     * hook {@link ReactiveServiceWritePreparation#prepareUpdate} is not run: it
     * carries server-managed values over a whole replacement, and a write by
     * field name is refused instead when it names one.
     * </p>
     *
     * {@snippet :
     *
     * Flow.Publisher<Token> revoked
     *     = tokenService.updateFieldsByIdIf(id, live, token.toBuilder().revokedAt(now).build(), Set.of("revokedAt"));
     * }
     *
     * @param  id       The identifier of the row to change.
     * @param  expected What the stored row must still match.
     * @param  model    Carries the new values of the named fields.
     * @param  fields   The names of the properties to write.
     * @return          A publisher emitting the row as written, or completing empty when no row matched.
     */
    @Override
    default Flow.Publisher<M> updateFieldsByIdIf(
        final I id, final FilterRequest expected, final M model, final Set<String> fields) {

        return withWritableFields(fields, () -> transactional(guarded(new WriteAttempt.Update<>(model),
            () -> ReactiveInputPortUpdateByIdIf.super.updateFieldsByIdIf(id, expected, model, fields))));
    }
}
