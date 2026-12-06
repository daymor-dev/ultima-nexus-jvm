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

package dev.daymor.ultimanexus.jvm.application.port.input.filter;

import java.io.Serializable;
import java.util.Optional;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.writable.ReplaceIdentity;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortUpdateByIdIf;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortExistsById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Input port for a compare-and-set write: replaces an entity only while its
 * stored row still matches a condition.
 *
 * <p>
 * Use it wherever the decision to write depends on the row's current state and
 * two callers may race: consuming a single-use token, claiming a queued job,
 * moving a record from one state to the next. The store checks the condition
 * together with the write, so exactly one of two concurrent callers gets the
 * row back; the other gets an empty result.
 * </p>
 *
 * <p>
 * The addressed id is authoritative ({@link ReplaceIdentity}): a model that carries another id is refused, but only for
 * a row the caller can see. A row of another tenant or subject answers as absent, an empty result, whatever the model
 * carries, so the refusal never tells that the row exists.
 * </p>
 *
 * {@snippet :
 *
 * FilterRequest unspent = FilterRequest.of(FilterCriterion.of("consumedAt", Operator.IS_NULL));
 *
 * Optional<Token> redeemed = tokenService.updateByIdIf(id, unspent, token.toBuilder().consumedAt(now).build());
 * // empty: somebody else spent it first
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        OutputPortUpdateByIdIf
 * @since      0.9.0
 */
public interface InputPortUpdateByIdIf<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Gets the output port performing the conditional write.
     *
     * @return The output port.
     */
    OutputPortUpdateByIdIf<I, M> getOutputPortUpdateByIdIf();

    /**
     * Returns the output port asking whether the addressed row is visible to the caller, which is the port the
     * replace by id asks too.
     *
     * {@snippet :
     *
     * boolean visible = port.getOutputPortExistsById().existsById(id);
     * }
     *
     * @return the existence port, scoped as the store scopes every read of the caller.
     */
    OutputPortExistsById<I> getOutputPortExistsById();

    /**
     * Replaces the entity identified by {@code id} only while its stored row
     * matches {@code expected}.
     *
     * {@snippet :
     *
     * Optional<Job> claimed = jobService.updateByIdIf(id, pending, job.toBuilder().state(RUNNING).build());
     * }
     *
     * @param  id       The identifier of the row to replace.
     * @param  expected What the stored row must still match.
     * @param  model    The replacement model; it may omit its own identifier, and one that carries another is
     *                  refused with an {@code InvalidInputException}, as every replacement by identifier is.
     * @return          The written model, or empty when no row matched.
     */
    default Optional<M> updateByIdIf(final I id, final FilterRequest expected, final M model) {

        if (ReplaceIdentity.refuses(id, model.getId()) && !getOutputPortExistsById().existsById(id)) {

            return Optional.empty();
        }
        ReplaceIdentity.require(id, model.getId(), model.getClass().getSimpleName());
        return getOutputPortUpdateByIdIf().updateByIdIf(id, expected, model);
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
     * Optional<Token> revoked
     *     = tokenService.updateFieldsByIdIf(id, live, token.toBuilder().revokedAt(now).build(), Set.of("revokedAt"));
     * }
     *
     * @param  id       The identifier of the row to change.
     * @param  expected What the stored row must still match.
     * @param  model    Carries the new values of the named fields.
     * @param  fields   The names of the properties to write; never empty, never
     *                  the identifier, the version or a value the server owns.
     * @return          The row as written, or empty when no row matched.
     */
    default Optional<M> updateFieldsByIdIf(
        final I id, final FilterRequest expected, final M model, final Set<String> fields) {

        return getOutputPortUpdateByIdIf().updateFieldsByIdIf(id, expected, model, fields);
    }
}
