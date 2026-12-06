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

package dev.daymor.ultimanexus.jvm.application.contract.privacy;

import dev.daymor.ultimanexus.jvm.annotation.ErasureStrategy;

/**
 * Lets an application take part in a data subject's erasure: refuse it beforehand, or finish it afterwards.
 *
 * <p>
 * Both methods run inside the erasure's transaction, which joins the caller's when there is one. A refusal from
 * {@link #beforeErase} therefore leaves nothing changed, and a failure in {@link #afterErase} rolls back everything
 * the erasure did, so work done here (deleting the subject's session tokens, forgetting a cache entry) stands or falls
 * with the erasure itself rather than being left half-applied.
 * </p>
 *
 * <p>
 * Declare any number of beans; each is consulted in bean order. Throw an unchecked exception from
 * {@link #beforeErase} to refuse; a {@code BaseException} such as a domain-invariant failure reaches the caller as its
 * usual status.
 * </p>
 *
 * {@snippet :
 *
 * @Component
 * class LastAdminGuard implements SubjectErasureListener {
 *
 *     @Override
 *     public void beforeErase(SubjectRef subject, ErasureStrategy strategy) {
 *
 *         if (admins.isLastAdmin(subject.subjectId())) {
 *
 *             throw new DomainInvariantException("The last administrator cannot be erased");
 *         }
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    SubjectDataPort
 * @since  0.9.0
 */
public interface SubjectErasureListener {

    /**
     * Called before anything is erased; throw to refuse the erasure.
     *
     * @param subject  the data subject about to be erased.
     * @param strategy the strategy the request asked for.
     */
    default void beforeErase(final SubjectRef subject, final ErasureStrategy strategy) {

        // No objection by default.
    }

    /**
     * Called after the erasure ran, in the same transaction; a failure here rolls the erasure back.
     *
     * @param subject  the data subject that was erased.
     * @param strategy the strategy the request asked for.
     * @param report   what the erasure removed and what it lawfully withheld.
     */
    default void afterErase(final SubjectRef subject, final ErasureStrategy strategy, final ErasureReport report) {

        // Nothing to finish by default.
    }
}
