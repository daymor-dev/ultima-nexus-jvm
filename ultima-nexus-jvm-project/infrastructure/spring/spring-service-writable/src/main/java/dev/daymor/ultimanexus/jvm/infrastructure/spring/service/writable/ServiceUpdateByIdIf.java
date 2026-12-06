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
import java.util.Optional;
import java.util.Set;

import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteAttempt;
import dev.daymor.ultimanexus.jvm.application.port.input.filter.InputPortUpdateByIdIf;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring-managed service interface for the compare-and-set write, extending
 * {@link InputPortUpdateByIdIf} with a read-write {@link Transactional}
 * boundary.
 *
 * <p>
 * The write goes through the same steps as a full replacement: the
 * server-owned values are prepared first (a {@code @StateMachine} entity keeps
 * its stored state, so its state still changes only through its transitions),
 * every registered write guard sees it as an update, and it runs in the
 * service's own transaction — which the store needs, because it holds the row
 * it decided on until that transaction commits. Only the store's write
 * differs: it carries the condition, so a caller that lost the race gets an
 * empty result instead of overwriting the winner's row.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class TokenService implements ServiceUpdateByIdIf<UUID, Token> {
 *
 *     @Override
 *     public OutputPortUpdateByIdIf<UUID, Token> getOutputPortUpdateByIdIf() {
 *
 *         return outputPort;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ServiceUpdateById
 * @see        ServiceUpdateByIdIfOwned
 * @since      0.9.0
 */
@Transactional(readOnly = true)
public interface ServiceUpdateByIdIf<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends InputPortUpdateByIdIf<I, M>, ServiceWriteGuarded<I, M>, ServiceWritePreparation<I, M> {

    @Override
    @Transactional
    default Optional<M> updateByIdIf(final I id, final FilterRequest expected, final M model) {

        final M prepared = prepareUpdate(id, model);

        checkWrite(new WriteAttempt.Update<>(prepared));
        return InputPortUpdateByIdIf.super.updateByIdIf(id, expected, prepared);
    }

    /**
     * Writes only the named fields while the row matches, after refusing a
     * selection naming a server-owned property and consulting the write guards.
     *
     * <p>
     * The guards see the model the caller built — the new values of the named
     * fields among the values it read — as an update. The replacement hook
     * {@link ServiceWritePreparation#prepareUpdate} is not run: it carries
     * server-managed values over a whole replacement, and a write by field name
     * is refused instead when it names one.
     * </p>
     *
     * {@snippet :
     *
     * Optional<Token> revoked
     *     = tokenService.updateFieldsByIdIf(id, live, token.toBuilder().revokedAt(now).build(), Set.of("revokedAt"));
     * }
     *
     * @param  id       The identifier of the row to change.
     * @param  expected What the stored row must still match.
     * @param  model    Carries the new values of the named fields.
     * @param  fields   The names of the properties to write.
     * @return          The row as written, or empty when no row matched.
     */
    @Override
    @Transactional
    default Optional<M> updateFieldsByIdIf(
        final I id, final FilterRequest expected, final M model, final Set<String> fields) {

        requireWritableFields(fields);
        checkWrite(new WriteAttempt.Update<>(model));
        return InputPortUpdateByIdIf.super.updateFieldsByIdIf(id, expected, model, fields);
    }
}
