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

package dev.daymor.ultimanexus.jvm.example.spring.security.privacy;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import dev.daymor.ultimanexus.jvm.annotation.ErasureStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ErasureReport;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectErasureListener;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;
import dev.daymor.ultimanexus.jvm.application.exception.DomainInvariantException;

/**
 * The application's say in an erasure: refuse it beforehand, finish it afterwards.
 *
 * <p>
 * A real application would check an invariant here (the last administrator cannot be erased) and drop
 * what lives outside the entity graph (the subject's sessions, a cache entry). This example keeps the
 * two decisions in memory so a functional test can drive them: a subject can be marked as refused, or
 * as one whose follow-up work fails. Both callbacks run inside the erasure's transaction, which is
 * what the example shows — a refusal leaves every row untouched, and a failing follow-up rolls the
 * erasure back rather than leaving the data gone and the follow-up undone.
 * </p>
 *
 * {@snippet :
 *
 * journal.refuse(customerId); // the next erasure of this customer is answered 422 and changes nothing
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Component
public class ErasureJournal implements SubjectErasureListener {

    /** The subjects whose erasure is refused. */
    private final Set<String> refused = ConcurrentHashMap.newKeySet();

    /** The subjects whose follow-up work fails. */
    private final Set<String> failingFollowUp = ConcurrentHashMap.newKeySet();

    /** Whether a transaction was active when each subject's follow-up ran. */
    private final Map<String, Boolean> transactionalFollowUps = new ConcurrentHashMap<>();

    /**
     * Refuses the next erasures of the subject.
     *
     * @param subjectId the subject's identifier.
     */
    public void refuse(final String subjectId) {

        refused.add(subjectId);
    }

    /**
     * Makes the follow-up work of the subject's erasure fail.
     *
     * @param subjectId the subject's identifier.
     */
    public void failFollowUp(final String subjectId) {

        failingFollowUp.add(subjectId);
    }

    /**
     * Forgets everything noted about the subject.
     *
     * @param subjectId the subject's identifier.
     */
    public void forget(final String subjectId) {

        refused.remove(subjectId);
        failingFollowUp.remove(subjectId);
        transactionalFollowUps.remove(subjectId);
    }

    /**
     * Returns whether the subject's follow-up ran inside a transaction.
     *
     * @param  subjectId the subject's identifier.
     * @return           {@code true} when it ran inside one, {@code false} when it ran outside one or did not run.
     */
    public boolean followedUpInTransaction(final String subjectId) {

        return transactionalFollowUps.getOrDefault(subjectId, Boolean.FALSE);
    }

    @Override
    public void beforeErase(final SubjectRef subject, final ErasureStrategy strategy) {

        if (refused.contains(subject.subjectId())) {

            throw new DomainInvariantException("This subject cannot be erased");
        }
    }

    @Override
    public void afterErase(final SubjectRef subject, final ErasureStrategy strategy, final ErasureReport report) {

        transactionalFollowUps.put(subject.subjectId(), TransactionSynchronizationManager.isActualTransactionActive());

        if (failingFollowUp.contains(subject.subjectId())) {

            throw new DomainInvariantException("The follow-up work for this subject failed");
        }
    }
}
