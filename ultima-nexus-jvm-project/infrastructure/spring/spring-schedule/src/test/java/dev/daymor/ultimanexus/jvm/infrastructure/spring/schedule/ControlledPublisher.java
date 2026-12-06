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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.schedule;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A publisher a test completes or fails by hand, recording whether it was subscribed and cancelled.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ControlledPublisher implements Flow.Publisher<Object> {

    /** How long a test waits for the subscription. */
    private static final long WAIT_SECONDS = 5;

    /** The subscriber of the run. */
    private final AtomicReference<Flow.Subscriber<? super Object>> subscriber = new AtomicReference<>();

    /** Completed when a subscriber arrives. */
    private final CompletableFuture<Void> subscribedSignal = new CompletableFuture<>();

    /** Whether the subscription was cancelled. */
    private final AtomicBoolean cancellation = new AtomicBoolean();

    @Override
    public void subscribe(final Flow.Subscriber<? super Object> next) {

        subscriber.set(next);
        next.onSubscribe(new Flow.Subscription() {

            @Override
            public void request(final long demand) {

                // Values are never emitted, so demand is irrelevant.
            }

            @Override
            public void cancel() {

                cancellation.set(true);
            }
        });
        subscribedSignal.complete(null);
    }

    void awaitSubscribed() throws InterruptedException, ExecutionException, TimeoutException {

        subscribedSignal.get(WAIT_SECONDS, TimeUnit.SECONDS);
    }

    boolean subscribed() {

        return subscribedSignal.isDone();
    }

    boolean cancelled() {

        return cancellation.get();
    }

    void complete() {

        subscriber.get().onComplete();
    }

    void completeOn(final String threadName) throws InterruptedException {

        final Thread thread = new Thread(this::complete, threadName);
        thread.start();
        thread.join();
    }

    void emit(final Object item) {

        subscriber.get().onNext(item);
    }

    void fail(final Throwable failure) {

        subscriber.get().onError(failure);
    }
}
