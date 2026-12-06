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
import java.util.Set;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortUpdateByIdIf;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive input port for a compare-and-set write: replaces an entity only
 * while its stored row still matches a condition.
 *
 * <p>
 * Use it wherever the decision to write depends on the row's current state and
 * two callers may race: consuming a single-use token, claiming a queued job,
 * moving a record from one state to the next. The condition is checked by the
 * store in the same statement that writes, so exactly one of two concurrent
 * callers gets the row back; the other's publisher completes empty.
 * </p>
 *
 * {@snippet :
 *
 * FilterRequest unspent = FilterRequest.of(FilterCriterion.of("consumedAt", Operator.IS_NULL));
 *
 * Mono<Token> redeemed
 *     = ReactorFlow.toMono(tokenService.updateByIdIf(id, unspent, token.toBuilder().consumedAt(now).build()));
 * // empty: somebody else spent it first
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortUpdateById
 * @since      0.9.0
 */
public interface ReactiveInputPortUpdateByIdIf<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> {

    /**
     * Gets the reactive output port performing the conditional write.
     *
     * @return The reactive output port.
     */
    ReactiveOutputPortUpdateByIdIf<I, M> getReactiveOutputPortUpdateByIdIf();

    /**
     * Replaces the entity identified by {@code id} only while its stored row
     * matches {@code expected}.
     *
     * {@snippet :
     *
     * Flow.Publisher<Job> claimed = jobService.updateByIdIf(id, pending, job.toBuilder().state(RUNNING).build());
     * }
     *
     * @param  id       The identifier of the row to replace.
     * @param  expected What the stored row must still match.
     * @param  model    The replacement model.
     * @return          A publisher emitting the written model, or completing
     *                  empty when no row matched.
     */
    default Flow.Publisher<M> updateByIdIf(final I id, final FilterRequest expected, final M model) {

        return getReactiveOutputPortUpdateByIdIf().updateByIdIf(id, expected, model);
    }

    /**
     * Replaces the row while it matches, ignoring the scope.
     *
     * <p>
     * An entity declaring no ownership has no rows to narrow, so the scope is
     * accepted and discarded; the owned peer overrides this overload and joins
     * the scope to the condition.
     * </p>
     *
     * {@snippet :
     *
     * Flow.Publisher<Job> claimed = jobService.updateByIdIf(scope, id, pending, running);
     * }
     *
     * @param  scope    The rows the caller may change, unused here.
     * @param  id       The identifier of the row to replace.
     * @param  expected What the stored row must still match.
     * @param  model    The replacement model.
     * @return          A publisher emitting the written model, or completing
     *                  empty when no row matched.
     */
    default Flow.Publisher<M> updateByIdIf(
        final OwnershipScope scope, final I id, final FilterRequest expected, final M model) {

        return updateByIdIf(id, expected, model);
    }

    /**
     * Writes only the named fields of {@code model} over the entity identified
     * by {@code id}, and only while its stored row matches {@code expected}.
     *
     * <p>
     * The write for a change that must not touch the other columns: revoking a
     * token, setting a first password, marking a job done. Replacing the whole
     * row would write back every column the caller read, losing a concurrent
     * edit of any of them; this writes just the named ones, decided by the
     * store in the same statement as the condition.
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
     * @param  fields   The names of the properties to write; never empty, never
     *                  the identifier, the version or a value the server owns.
     * @return          A publisher emitting the row as written, or completing
     *                  empty when no row matched.
     */
    default Flow.Publisher<M> updateFieldsByIdIf(
        final I id, final FilterRequest expected, final M model, final Set<String> fields) {

        return getReactiveOutputPortUpdateByIdIf().updateFieldsByIdIf(id, expected, model, fields);
    }

    /**
     * Writes the named fields while the row matches, ignoring the scope.
     *
     * <p>
     * An entity declaring no ownership has no rows to narrow, so the scope is
     * accepted and discarded; the owned peer overrides this overload and joins
     * the scope to the condition.
     * </p>
     *
     * {@snippet :
     *
     * Flow.Publisher<Job> done = jobService.updateFieldsByIdIf(scope, id, running, finished, Set.of("state"));
     * }
     *
     * @param  scope    The rows the caller may change, unused here.
     * @param  id       The identifier of the row to change.
     * @param  expected What the stored row must still match.
     * @param  model    Carries the new values of the named fields.
     * @param  fields   The names of the properties to write.
     * @return          A publisher emitting the row as written, or completing
     *                  empty when no row matched.
     */
    default Flow.Publisher<M> updateFieldsByIdIf(
        final OwnershipScope scope, final I id, final FilterRequest expected, final M model, final Set<String> fields) {

        return updateFieldsByIdIf(id, expected, model, fields);
    }
}
