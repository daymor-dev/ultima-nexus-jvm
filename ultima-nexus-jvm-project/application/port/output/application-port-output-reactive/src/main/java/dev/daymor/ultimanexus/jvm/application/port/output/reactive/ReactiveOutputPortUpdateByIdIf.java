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
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive output port for a compare-and-set write: replaces the entity
 * identified by {@code id} only while the stored row still matches a
 * condition.
 *
 * <p>
 * The condition travels into the store's own write — one
 * {@code UPDATE … WHERE id = ? AND <condition>} — so the store, not the
 * application, decides which of two concurrent callers wins. Reading the row,
 * checking it in code and then writing it lets both callers pass the check
 * before either writes: a single-use token redeemed twice, a job claimed by
 * two workers, a state transition taken twice.
 * </p>
 *
 * <p>
 * The publisher emits the written entity when the row matched, and completes
 * empty when it did not — because it is absent or because another write got
 * there first. The two are deliberately one answer: by the time a caller could
 * tell them apart, the answer may already have changed.
 * </p>
 *
 * {@snippet :
 *
 * FilterRequest unspent = FilterRequest.of(FilterCriterion.of("consumedAt", Operator.IS_NULL));
 *
 * Flow.Publisher<Token> spent = outputPort.updateByIdIf(id, unspent, token.toBuilder().consumedAt(now).build());
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveOutputPortUpdateById
 * @see        ReactiveOutputPortUpdateByIdIfOwned
 * @since      0.9.0
 */
public interface ReactiveOutputPortUpdateByIdIf<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> {

    /**
     * Replaces the entity identified by {@code id} only while its stored row
     * matches {@code expected}.
     *
     * {@snippet :
     *
     * Flow.Publisher<Job> claimed = outputPort.updateByIdIf(id, pending, job.toBuilder().state(RUNNING).build());
     * }
     *
     * @param  id       The identifier of the row to replace.
     * @param  expected What the stored row must still match; an empty filter
     *                  only requires the row to exist.
     * @param  model    The replacement, carrying the same identifier.
     * @return          A publisher emitting the written entity, or completing
     *                  empty when no row matched.
     */
    Flow.Publisher<M> updateByIdIf(I id, FilterRequest expected, M model);

    /**
     * Writes only the named fields of {@code model} over the entity identified
     * by {@code id}, and only while its stored row matches {@code expected}.
     *
     * <p>
     * One {@code UPDATE … SET <named columns> WHERE id = ? AND <condition>}: the
     * columns not named are not part of the statement, so a concurrent change
     * to them survives where a replacement built from a read would write it
     * back. For an entity with a version the stored version must still equal
     * the model's (when it carries one) and the write advances it.
     * </p>
     *
     * {@snippet :
     *
     * Flow.Publisher<Account> revoked = outputPort.updateFieldsByIdIf(id, notYetRevoked,
     *     account.toBuilder().revokedAt(now).build(), Set.of("revokedAt"));
     * }
     *
     * @param  id       The identifier of the row to change.
     * @param  expected What the stored row must still match; an empty filter
     *                  only requires the row to exist.
     * @param  model    Carries the new values of the named fields.
     * @param  fields   The names of the properties to write; never empty, never
     *                  the identifier or the version, and each must be a
     *                  scalar property of the entity.
     * @return          A publisher emitting the row as written, or completing
     *                  empty when no row matched; it fails with an
     *                  {@link IllegalArgumentException} when {@code fields}
     *                  is empty or names a property that cannot be written
     *                  this way.
     */
    Flow.Publisher<M> updateFieldsByIdIf(I id, FilterRequest expected, M model, Set<String> fields);
}
