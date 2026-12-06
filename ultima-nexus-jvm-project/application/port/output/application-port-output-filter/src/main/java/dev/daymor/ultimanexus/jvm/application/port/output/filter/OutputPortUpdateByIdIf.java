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

package dev.daymor.ultimanexus.jvm.application.port.output.filter;

import java.io.Serializable;
import java.util.Optional;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Output port for a compare-and-set write: replaces the entity identified by
 * {@code id} only while the stored row still matches a condition.
 *
 * <p>
 * The store decides the condition together with the write, so it, not the
 * application, decides which of two concurrent callers wins. Reading the row,
 * checking it in code and then writing it lets both callers pass the check
 * before either writes: a single-use token redeemed twice, a job claimed by
 * two workers, a state transition taken twice.
 * </p>
 *
 * <p>
 * The result holds the written entity when the row matched, and is empty when
 * it did not — because it is absent or because another write got there first.
 * The two are deliberately one answer: by the time a caller could tell them
 * apart, the answer may already have changed. For an entity with a version the
 * stored version must also equal the replacement's, and the write advances it.
 * </p>
 *
 * {@snippet :
 *
 * FilterRequest unspent = FilterRequest.of(FilterCriterion.of("consumedAt", Operator.IS_NULL));
 *
 * Optional<Token> spent = outputPort.updateByIdIf(id, unspent, token.toBuilder().consumedAt(now).build());
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        OutputPortUpdateFiltered
 * @since      0.9.0
 */
public interface OutputPortUpdateByIdIf<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Replaces the entity identified by {@code id} only while its stored row
     * matches {@code expected}.
     *
     * {@snippet :
     *
     * Optional<Job> claimed = outputPort.updateByIdIf(id, pending, job.toBuilder().state(RUNNING).build());
     * }
     *
     * @param  id       The identifier of the row to replace.
     * @param  expected What the stored row must still match; an empty filter
     *                  only requires the row to exist.
     * @param  model    The replacement.
     * @return          The written entity, or empty when no row matched.
     */
    Optional<M> updateByIdIf(I id, FilterRequest expected, M model);

    /**
     * Writes only the named fields of {@code model} over the entity identified
     * by {@code id}, and only while its stored row matches {@code expected}.
     *
     * <p>
     * The columns not named are not part of the write, so a concurrent change
     * to them survives: a replacement built from a read would write every
     * column back and lose it. The store decides the condition together with
     * the write, exactly as for {@link #updateByIdIf}. For an entity with a
     * version the stored version must still equal the model's (when it carries
     * one) and the write advances it.
     * </p>
     *
     * {@snippet :
     *
     * FilterRequest live = FilterRequest.of(FilterCriterion.of("revokedAt", Operator.IS_NULL));
     *
     * Optional<Account> revoked
     *     = outputPort.updateFieldsByIdIf(id, live, account.toBuilder().revokedAt(now).build(), Set.of("revokedAt"));
     * }
     *
     * @param  id                       The identifier of the row to change.
     * @param  expected                 What the stored row must still match; an empty filter
     *                                  only requires the row to exist.
     * @param  model                    Carries the new values of the named fields.
     * @param  fields                   The names of the properties to write; never empty, never
     *                                  the identifier or the version, and each must be a
     *                                  scalar property of the entity.
     * @return                          The row as written, or empty when no row matched.
     * @throws IllegalArgumentException when {@code fields} is empty or names a
     *                                  property that cannot be written this way.
     */
    Optional<M> updateFieldsByIdIf(I id, FilterRequest expected, M model, Set<String> fields);
}
