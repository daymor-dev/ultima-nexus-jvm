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

import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.annotation.ErasureStrategy;

/**
 * The reactive peer of {@link SubjectErasureListener}: refuse an erasure beforehand, or finish it afterwards, without
 * blocking.
 *
 * <p>
 * Each method returns a publisher that completes when its work is done. Both run inside the erasure's reactive
 * transaction, which joins the subscriber's when there is one: a publisher failing in {@link #beforeErase} leaves
 * nothing changed, and one failing in {@link #afterErase} rolls back everything the erasure did.
 * </p>
 *
 * {@snippet :
 *
 * @Component
 * class ForgetSessions implements ReactiveSubjectErasureListener {
 *
 *     @Override
 *     public Flow.Publisher<Void> afterErase(SubjectRef subject, ErasureStrategy strategy, ErasureReport report) {
 *
 *         return ReactorFlow.toFlow(sessions.deleteBySubject(subject.subjectId()));
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    SubjectErasureListener
 * @since  0.9.0
 */
public interface ReactiveSubjectErasureListener {

    /**
     * Called before anything is erased; fail the publisher to refuse the erasure.
     *
     * @param  subject  the data subject about to be erased.
     * @param  strategy the strategy the request asked for.
     * @return          a publisher completing when the check is done.
     */
    default Flow.Publisher<Void> beforeErase(final SubjectRef subject, final ErasureStrategy strategy) {

        return none();
    }

    /**
     * Called after the erasure ran, in the same transaction; a failure here rolls the erasure back.
     *
     * @param  subject  the data subject that was erased.
     * @param  strategy the strategy the request asked for.
     * @param  report   what the erasure removed and what it lawfully withheld.
     * @return          a publisher completing when the follow-up work is done.
     */
    default Flow.Publisher<Void> afterErase(
        final SubjectRef subject, final ErasureStrategy strategy, final ErasureReport report) {

        return none();
    }

    /**
     * Returns a publisher that completes at once without emitting — the answer of a method with nothing to do.
     *
     * @return an empty, already-complete publisher.
     */
    static Flow.Publisher<Void> none() {

        return subscriber -> {

            subscriber.onSubscribe(new Flow.Subscription() {

                @Override
                public void request(final long demand) {

                    // Nothing is ever emitted, so demand is irrelevant.
                }

                @Override
                public void cancel() {

                    // Nothing is held, so there is nothing to release.
                }
            });
            subscriber.onComplete();
        };
    }
}
