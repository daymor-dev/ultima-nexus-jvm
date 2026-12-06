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

package dev.daymor.ultimanexus.jvm.application.port.output.reactive;

import java.io.Serializable;
import java.util.Set;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive output port for the compare-and-set write of an owned entity,
 * narrowed to the rows the caller may change.
 *
 * <p>
 * The caller's scope joins the condition in the same statement, so a row the
 * caller may not write is simply one that does not match: the write affects
 * nothing and completes empty, exactly as for an absent id, without revealing
 * that the row exists. Without the scope a caller holding an identifier could
 * set another subject's row whenever its condition happened to hold.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Playlist> renamed = outputPort.updateByIdIf(scope, id, unlocked, playlist);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveOutputPortWriteByIdOwned
 * @since      0.9.0
 */
public interface ReactiveOutputPortUpdateByIdIfOwned<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> extends ReactiveOutputPortUpdateByIdIf<I, M> {

    /**
     * Replaces the entity identified by {@code id} only while its stored row
     * matches {@code expected} and lies within the caller's scope.
     *
     * {@snippet :
     *
     * Flow.Publisher<Playlist> renamed = outputPort.updateByIdIf(scope.writable(), id, unlocked, playlist);
     * }
     *
     * @param  scope    The rows the caller may change.
     * @param  id       The identifier of the row to replace.
     * @param  expected What the stored row must still match.
     * @param  model    The replacement, carrying the same identifier.
     * @return          A publisher emitting the written entity, or completing
     *                  empty when no row in scope matched.
     */
    Flow.Publisher<M> updateByIdIf(OwnershipScope scope, I id, FilterRequest expected, M model);

    /**
     * Refuses every row: a write that states no scope reaches nothing, as the
     * other owned ports do.
     *
     * {@snippet :
     *
     * Flow.Publisher<Playlist> none = outputPort.updateByIdIf(id, unlocked, playlist);
     * }
     *
     * @param  id       The identifier of the row to replace.
     * @param  expected What the stored row must still match.
     * @param  model    The replacement.
     * @return          A publisher completing empty.
     */
    @Override
    default Flow.Publisher<M> updateByIdIf(final I id, final FilterRequest expected, final M model) {

        return updateByIdIf(OwnershipScope.closed(), id, expected, model);
    }

    /**
     * Writes only the named fields over the entity identified by {@code id}
     * only while its stored row matches {@code expected} and lies within the
     * caller's scope.
     *
     * {@snippet :
     *
     * Flow.Publisher<Playlist> renamed
     *     = outputPort.updateFieldsByIdIf(scope.writable(), id, unlocked, playlist, Set.of("name"));
     * }
     *
     * @param  scope    The rows the caller may change.
     * @param  id       The identifier of the row to change.
     * @param  expected What the stored row must still match.
     * @param  model    Carries the new values of the named fields.
     * @param  fields   The names of the properties to write.
     * @return          A publisher emitting the row as written, or completing
     *                  empty when no row in scope matched.
     */
    Flow.Publisher<M>
        updateFieldsByIdIf(OwnershipScope scope, I id, FilterRequest expected, M model, Set<String> fields);

    /**
     * Refuses every row: a write that states no scope reaches nothing, as the
     * other owned ports do.
     *
     * {@snippet :
     *
     * Flow.Publisher<Playlist> none = outputPort.updateFieldsByIdIf(id, unlocked, playlist, Set.of("name"));
     * }
     *
     * @param  id       The identifier of the row to change.
     * @param  expected What the stored row must still match.
     * @param  model    Carries the new values of the named fields.
     * @param  fields   The names of the properties to write.
     * @return          A publisher completing empty.
     */
    @Override
    default Flow.Publisher<M> updateFieldsByIdIf(
        final I id, final FilterRequest expected, final M model, final Set<String> fields) {

        return updateFieldsByIdIf(OwnershipScope.closed(), id, expected, model, fields);
    }
}
