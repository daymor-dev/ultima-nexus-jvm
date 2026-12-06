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

package dev.daymor.ultimanexus.jvm.application.port.output.export;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Emits a fixed prefix, then everything a second publisher emits.
 *
 * <p>
 * The {@link Flow} equivalent of a reactive library's {@code concatWith}: the
 * prefix elements are delivered first, and the second publisher is subscribed
 * to only once they are exhausted. Demand is tracked across the boundary, so
 * the combined stream never signals more elements than the subscriber asked
 * for — the alternative, folding the prefix into the first element of the
 * second publisher, changes that element's contents to work around a demand
 * problem concatenation already solves.
 * </p>
 *
 * <p>
 * The second publisher must be <em>cold</em>: it is subscribed to only once
 * the prefix is exhausted, so a hot publisher that emits before then would
 * lose those elements. The export row publisher is cold — it re-runs the
 * read query on each subscription — which is the intended use.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<byte[]> document = new ConcatPublisher<>(List.of(header), rows);
 * }
 *
 * @param  <T> the element type.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public final class ConcatPublisher<T> implements Flow.Publisher<T> {

    /** The elements emitted before the source is subscribed to. */
    private final List<T> prefix;

    /** The publisher supplying everything after the prefix. */
    private final Flow.Publisher<T> source;

    /**
     * Creates a publisher emitting {@code leading} before {@code rest}.
     *
     * @param leading the elements to emit first.
     * @param rest    the publisher supplying the remainder.
     */
    public ConcatPublisher(final List<T> leading, final Flow.Publisher<T> rest) {

        this.prefix = List.copyOf(leading);
        this.source = Objects.requireNonNull(rest, "rest");
    }

    @Override
    public void subscribe(final Flow.Subscriber<? super T> subscriber) {

        Objects.requireNonNull(subscriber, "subscriber");
        subscriber.onSubscribe(new ConcatSubscription(subscriber));
    }

    /**
     * Serves the prefix from the subscriber's demand, then hands the
     * remaining demand to the source subscription.
     */
    private final class ConcatSubscription implements Flow.Subscription {

        /** The subscriber receiving the combined stream. */
        private final Flow.Subscriber<? super T> downstream;

        /** How many prefix elements have been delivered. */
        private final AtomicLong delivered = new AtomicLong();

        /** The source subscription, once the prefix is exhausted. */
        private final AtomicReference<Flow.Subscription> upstream = new AtomicReference<>();

        /** Whether the source has been subscribed to. */
        private final AtomicBoolean sourceStarted = new AtomicBoolean();

        /** Whether the stream has been cancelled. */
        private final AtomicBoolean cancelled = new AtomicBoolean();

        /**
         * Demand that belongs to the source but has not yet been requested
         * from it — because the source is still being subscribed to. It is
         * drained once the subscription arrives, so a {@code request} racing
         * the subscription is never lost.
         */
        private final AtomicLong pendingSourceDemand = new AtomicLong();

        ConcatSubscription(final Flow.Subscriber<? super T> subscriber) {

            this.downstream = subscriber;
        }

        @Override
        public void request(final long count) {

            if (count <= 0) {

                downstream.onError(new IllegalArgumentException("A subscriber must request a positive number."));
                return;
            }
            final long remaining = drainPrefix(count);

            if (remaining > 0 || delivered.get() >= prefix.size()) {

                requestFromSource(remaining);
            }
        }

        @Override
        public void cancel() {

            cancelled.set(true);
            final Flow.Subscription subscription = upstream.get();

            if (subscription != null) {

                subscription.cancel();
            }
        }

        /**
         * Emits as much of the prefix as the demand covers.
         *
         * @param  count the demand signalled.
         * @return       the demand left over for the source.
         */
        private long drainPrefix(final long count) {

            long left = count;

            while (left > 0 && !cancelled.get()) {

                final long index = delivered.get();

                if (index >= prefix.size() || !delivered.compareAndSet(index, index + 1)) {

                    break;
                }
                downstream.onNext(prefix.get((int) index));
                left--;
            }
            return left;
        }

        private void requestFromSource(final long count) {

            if (cancelled.get() || count <= 0) {

                return;
            }
            // Record the demand first, then drain whatever is recorded. A
            // request racing the subscription leaves its demand here for the
            // subscription to pick up; a request arriving after leaves it here
            // for this same drain to forward. Either way no demand is lost.
            pendingSourceDemand.addAndGet(count);

            if (sourceStarted.compareAndSet(false, true)) {

                source.subscribe(new SourceSubscriber<>(downstream, upstream, this::drainSourceDemand));
                return;
            }
            drainSourceDemand();
        }

        /**
         * Forwards all demand accumulated for the source, once the source
         * subscription is known. A no-op until the subscription arrives.
         */
        private void drainSourceDemand() {

            final Flow.Subscription subscription = upstream.get();

            if (subscription == null) {

                return;
            }
            final long demand = pendingSourceDemand.getAndSet(0);

            if (demand > 0) {

                subscription.request(demand);
            }
        }
    }

    /**
     * Forwards the source's signals downstream, and hands the stored
     * subscription back so the accumulated demand can be drained onto it.
     *
     * @param <T> the element type.
     */
    private static final class SourceSubscriber<T> implements Flow.Subscriber<T> {

        /** The subscriber receiving the combined stream. */
        private final Flow.Subscriber<? super T> downstream;

        /** Where the source subscription is published for cancellation. */
        private final AtomicReference<Flow.Subscription> holder;

        /** Drains the accumulated demand once the subscription is stored. */
        private final Runnable onSubscribed;

        SourceSubscriber(
            final Flow.Subscriber<? super T> subscriber, final AtomicReference<Flow.Subscription> subscriptionHolder,
            final Runnable subscribedCallback) {

            this.downstream = subscriber;
            this.holder = subscriptionHolder;
            this.onSubscribed = subscribedCallback;
        }

        @Override
        public void onSubscribe(final Flow.Subscription subscription) {

            // Publish the subscription before draining, so the drain sees it.
            holder.set(subscription);
            onSubscribed.run();
        }

        @Override
        public void onNext(final T item) {

            downstream.onNext(item);
        }

        @Override
        public void onError(final Throwable throwable) {

            downstream.onError(throwable);
        }

        @Override
        public void onComplete() {

            downstream.onComplete();
        }
    }
}
