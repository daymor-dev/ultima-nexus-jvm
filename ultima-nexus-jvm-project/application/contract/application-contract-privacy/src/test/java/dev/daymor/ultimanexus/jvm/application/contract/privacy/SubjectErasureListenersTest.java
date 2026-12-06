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

import java.time.Instant;
import java.util.List;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.ErasureStrategy;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the default behaviour of {@link SubjectErasureListener} and {@link ReactiveSubjectErasureListener}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SubjectErasureListenersTest {

    /** The subject the callbacks are about. */
    private static final SubjectRef SUBJECT = SubjectRef.of("Customer", "cust-1");

    @Test
    void shouldObjectToNothingWhenTheBlockingListenerOverridesNothing() {

        final SubjectErasureListener listener = new SubjectErasureListener() {

            // Inherits both defaults.
        };

        listener.beforeErase(SUBJECT, ErasureStrategy.ANONYMIZE);
        listener.afterErase(SUBJECT, ErasureStrategy.ANONYMIZE,
            ErasureReport.complete(SUBJECT, Instant.EPOCH, null, List.of()));

        assertThat(listener).isNotNull();
    }

    @Test
    void shouldCompleteAtOnceWithoutEmittingWhenThePublisherHasNothingToDo() {

        final AtomicBoolean completed = new AtomicBoolean();
        final AtomicInteger emitted = new AtomicInteger();

        ReactiveSubjectErasureListener.none().subscribe(new Flow.Subscriber<>() {

            @Override
            public void onSubscribe(final Flow.Subscription subscription) {

                subscription.request(1);
            }

            @Override
            public void onNext(final Void item) {

                emitted.incrementAndGet();
            }

            @Override
            public void onError(final Throwable throwable) {

                throw new AssertionError(throwable);
            }

            @Override
            public void onComplete() {

                completed.set(true);
            }
        });

        assertThat(completed).isTrue();
        assertThat(emitted).hasValue(0);
    }

    @Test
    void shouldDefaultBothReactiveCallbacksToNothingToDo() {

        final ReactiveSubjectErasureListener listener = new ReactiveSubjectErasureListener() {

            // Inherits both defaults.
        };
        final AtomicInteger completions = new AtomicInteger();
        final Flow.Subscriber<Void> counting = new Flow.Subscriber<>() {

            @Override
            public void onSubscribe(final Flow.Subscription subscription) {

                subscription.request(1);
            }

            @Override
            public void onNext(final Void item) {

                throw new AssertionError("nothing may be emitted");
            }

            @Override
            public void onError(final Throwable throwable) {

                throw new AssertionError(throwable);
            }

            @Override
            public void onComplete() {

                completions.incrementAndGet();
            }
        };

        listener.beforeErase(SUBJECT, ErasureStrategy.ANONYMIZE).subscribe(counting);
        listener
            .afterErase(SUBJECT, ErasureStrategy.ANONYMIZE,
                ErasureReport.complete(SUBJECT, Instant.EPOCH, null, List.of()))
            .subscribe(counting);

        assertThat(completions).hasValue(2);
    }
}
