/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.application.contract.account;

import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * A publisher of no value that runs a piece of blocking work once, on the thread that requests, when it is asked.
 *
 * <p>
 * It completes when the work returns and fails with what the work throws. Nothing runs before a request, so a
 * transaction bound to the requesting thread applies to the work.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Void> check = new DeferredPublisher(() -> verify(account));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class DeferredPublisher implements Flow.Publisher<Void> {

    /** The work to run. */
    private final Runnable work;

    /**
     * Creates the publisher.
     *
     * @param work the work, run on the first request.
     */
    DeferredPublisher(final Runnable work) {

        this.work = work;
    }

    /**
     * A publisher that completes at once.
     *
     * @return a publisher with nothing to run.
     */
    static DeferredPublisher nothing() {

        return new DeferredPublisher(() -> {

            // Nothing to do.
        });
    }

    @Override
    public void subscribe(final Flow.Subscriber<? super Void> subscriber) {

        final AtomicBoolean started = new AtomicBoolean();

        subscriber.onSubscribe(new Flow.Subscription() {

            @Override
            public void request(final long requested) {

                if (requested > 0 && started.compareAndSet(false, true)) {

                    run(subscriber);
                }
            }

            @Override
            public void cancel() {

                started.set(true);
            }
        });
    }

    @SuppressWarnings({
        "checkstyle:IllegalCatch", "PMD.AvoidCatchingGenericException"
    })
    private void run(final Flow.Subscriber<? super Void> subscriber) {

        try {

            work.run();
        } catch (final RuntimeException failure) {

            subscriber.onError(failure);
            return;
        }
        subscriber.onComplete();
    }
}
