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

package dev.daymor.ultimanexus.jvm.application.contract.enrichment;

import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The context of a source that needs none.
 *
 * {@snippet :
 *
 * Flow.Publisher<NoContext> context = NoContext.publisher();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum NoContext {

    /** The only value. */
    INSTANCE;

    /**
     * Returns a publisher emitting {@link #INSTANCE} once, for {@link EnrichmentSource#context(java.util.List)}.
     *
     * {@snippet :
     *
     * Flow.Publisher<NoContext> context = NoContext.publisher();
     * }
     *
     * @return the publisher.
     */
    public static Flow.Publisher<NoContext> publisher() {

        return subscriber -> subscriber.onSubscribe(new OneShot(subscriber));
    }

    /** Emits the one value on the first request. */
    private static final class OneShot implements Flow.Subscription {

        /** Whether the value was emitted or the subscription cancelled. */
        private final AtomicBoolean done = new AtomicBoolean();

        /** Receives the value. */
        private final Flow.Subscriber<? super NoContext> subscriber;

        OneShot(final Flow.Subscriber<? super NoContext> receiver) {

            this.subscriber = receiver;
        }

        @Override
        public void request(final long demand) {

            if (demand <= 0) {

                subscriber.onError(new IllegalArgumentException("demand must be positive"));
            } else if (done.compareAndSet(false, true)) {

                subscriber.onNext(INSTANCE);
                subscriber.onComplete();
            }
        }

        @Override
        public void cancel() {

            done.set(true);
        }
    }
}
