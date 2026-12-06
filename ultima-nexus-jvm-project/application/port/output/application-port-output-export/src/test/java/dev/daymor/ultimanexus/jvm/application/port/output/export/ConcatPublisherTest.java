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

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Flow;
import java.util.concurrent.SubmissionPublisher;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ConcatPublisher}, verifying that the prefix is
 * delivered before the source, that demand is honoured across the boundary
 * — including incremental {@code request(1)} — and that the total number of
 * elements never exceeds what was requested.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// The completion tests close their SubmissionPublisher inline, right after submitting, because the
// close IS the completion signal the assertion waits on — try-with-resources would defer it past the
// await and deadlock.
@SuppressWarnings("PMD.CloseResource")
class ConcatPublisherTest {

    /** The prefix the fixtures concatenate ahead of the source. */
    private static final List<String> PREFIX = List.of("h1", "h2");

    /** The total elements of the prefix-plus-two-rows fixture. */
    private static final int PREFIX_AND_TWO_ROWS = 4;

    /** The prefix count plus one source row. */
    private static final int PREFIX_AND_ONE_ROW = 3;

    private static SubmissionPublisher<String> source() {

        return new SubmissionPublisher<>();
    }

    /**
     * Returns a cold publisher that replays a fixed list to each
     * subscriber, honouring demand one element at a time — the shape of the
     * row publisher {@link ConcatPublisher} is used with in production.
     *
     * @param  items the elements the source replays.
     * @return       the cold publisher.
     */
    private static Flow.Publisher<String> cold(final List<String> items) {

        return subscriber -> subscriber.onSubscribe(new ReplaySubscription(subscriber, items));
    }

    @Test
    void shouldEmitThePrefixBeforeTheSource() {

        final SubmissionPublisher<String> source = source();

        final ConcatPublisher<String> concat = new ConcatPublisher<>(PREFIX, source);
        final RecordingSubscriber subscriber = new RecordingSubscriber(Long.MAX_VALUE);
        concat.subscribe(subscriber);

        source.submit("r1");
        source.submit("r2");
        source.close();
        subscriber.awaitCompletion();

        assertThat(subscriber.items()).containsExactly("h1", "h2", "r1", "r2");
    }

    @Test
    void shouldDeliverEverythingWhenNoPrefixIsGiven() {

        final SubmissionPublisher<String> source = source();

        final RecordingSubscriber subscriber = new RecordingSubscriber(Long.MAX_VALUE);
        new ConcatPublisher<>(List.of(), source).subscribe(subscriber);

        source.submit("r1");
        source.close();
        subscriber.awaitCompletion();

        assertThat(subscriber.items()).containsExactly("r1");
    }

    @Test
    void shouldEmitOnlyThePrefixWhenTheSourceIsEmpty() {

        final SubmissionPublisher<String> source = source();

        final RecordingSubscriber subscriber = new RecordingSubscriber(Long.MAX_VALUE);
        new ConcatPublisher<>(PREFIX, source).subscribe(subscriber);

        source.close();
        subscriber.awaitCompletion();

        assertThat(subscriber.items()).containsExactly("h1", "h2");
    }

    @Test
    void shouldHonourIncrementalOneByOneDemand() {

        final PullSubscriber subscriber = new PullSubscriber();
        new ConcatPublisher<>(PREFIX, cold(List.of("r1", "r2"))).subscribe(subscriber);

        // Pull one element at a time across the prefix/source boundary, so a
        // request that first exhausts the prefix and then reaches the source
        // is served rather than lost at the hand-over.
        subscriber.pull(1);
        subscriber.pull(1);
        subscriber.pull(1);
        subscriber.pull(1);
        subscriber.awaitCount(PREFIX_AND_TWO_ROWS);

        assertThat(subscriber.items()).containsExactly("h1", "h2", "r1", "r2");
    }

    @Test
    void shouldNeverExceedTheRequestedCount() {

        final PullSubscriber subscriber = new PullSubscriber();
        new ConcatPublisher<>(PREFIX, cold(List.of("r1", "r2"))).subscribe(subscriber);

        subscriber.pull(PREFIX_AND_ONE_ROW);
        subscriber.awaitCount(PREFIX_AND_ONE_ROW);

        assertThat(subscriber.items()).as("two prefix elements plus one source element, and no more")
            .containsExactly("h1", "h2", "r1");
    }

    @Test
    void shouldStopDeliveringAfterCancellation() {

        final PullSubscriber subscriber = new PullSubscriber();
        new ConcatPublisher<>(PREFIX, cold(List.of("r1", "r2"))).subscribe(subscriber);

        subscriber.pull(1);
        subscriber.awaitCount(1);
        subscriber.cancel();
        subscriber.pull(1);

        assertThat(subscriber.items()).as("nothing is delivered after cancel").containsExactly("h1");
    }

    @Test
    void shouldErrorOnNonPositiveDemand() {

        final PullSubscriber subscriber = new PullSubscriber();
        new ConcatPublisher<>(PREFIX, cold(List.of("r1"))).subscribe(subscriber);

        subscriber.pull(0);

        assertThat(subscriber.error()).isInstanceOf(IllegalArgumentException.class);
    }

    /** Requests everything up front and records what arrives. */
    private static final class RecordingSubscriber implements Flow.Subscriber<String> {

        /** The items received, in order. */
        private final List<String> received = new ArrayList<>();

        /** Released once the stream terminates. */
        private final CountDownLatch done = new CountDownLatch(1);

        /** The demand requested on subscribe. */
        private final long demand;

        RecordingSubscriber(final long initialDemand) {

            this.demand = initialDemand;
        }

        @Override
        public void onSubscribe(final Flow.Subscription subscription) {

            subscription.request(demand);
        }

        @Override
        public void onNext(final String item) {

            received.add(item);
        }

        @Override
        public void onError(final Throwable throwable) {

            done.countDown();
        }

        @Override
        public void onComplete() {

            done.countDown();
        }

        void awaitCompletion() {

            try {

                done.await();
            } catch (final InterruptedException interrupted) {

                Thread.currentThread().interrupt();
            }
        }

        List<String> items() {

            return List.copyOf(received);
        }
    }

    /** Pulls elements one request at a time so demand can be exercised. */
    private static final class PullSubscriber implements Flow.Subscriber<String> {

        /** The longest a wait for expected elements runs, in milliseconds. */
        private static final long MAX_WAIT_MILLIS = 2_000;

        /** The interval between element-count checks, in milliseconds. */
        private static final long POLL_MILLIS = 5;

        /** The items received, in order. */
        private final List<String> received = new CopyOnWriteArrayList<>();

        /** The subscription demand is signalled through. */
        private final AtomicReference<Flow.@Nullable Subscription> subscription = new AtomicReference<>();

        /** The error the stream failed with, or {@code null}. */
        private final AtomicReference<@Nullable Throwable> failure = new AtomicReference<>();

        @Override
        public void onSubscribe(final Flow.Subscription rowSubscription) {

            this.subscription.set(rowSubscription);
        }

        @Override
        public void onNext(final String item) {

            received.add(item);
        }

        @Override
        public void onError(final Throwable throwable) {

            this.failure.set(throwable);
        }

        @Override
        public void onComplete() {

            // Terminal signal ignored — the tests assert on the collected items.
        }

        void pull(final long count) {

            final Flow.Subscription current = subscription.get();

            if (current != null) {

                current.request(count);
            }
        }

        void cancel() {

            final Flow.Subscription current = subscription.get();

            if (current != null) {

                current.cancel();
            }
        }

        void awaitCount(final int count) {

            long waited = 0;

            while (received.size() < count && failure.get() == null && waited < MAX_WAIT_MILLIS) {

                try {

                    Thread.sleep(POLL_MILLIS);
                } catch (final InterruptedException interrupted) {

                    Thread.currentThread().interrupt();
                    return;
                }
                waited += POLL_MILLIS;
            }
        }

        List<String> items() {

            return List.copyOf(received);
        }

        @Nullable
        Throwable error() {

            return failure.get();
        }
    }

    /** Replays a fixed list to one subscriber, one element per requested. */
    private static final class ReplaySubscription implements Flow.Subscription {

        /** The subscriber the elements are replayed to. */
        private final Flow.Subscriber<? super String> subscriber;

        /** The elements to replay. */
        private final List<String> items;

        /** The next element to emit. */
        private int index;

        /** Whether completion has been signalled. */
        private final AtomicBoolean done = new AtomicBoolean();

        ReplaySubscription(final Flow.Subscriber<? super String> target, final List<String> replayed) {

            this.subscriber = target;
            this.items = List.copyOf(replayed);
        }

        @Override
        public void request(final long count) {

            for (long served = 0; served < count && index < items.size(); served++) {

                subscriber.onNext(items.get(index));
                index++;
            }

            if (index >= items.size() && done.compareAndSet(false, true)) {

                subscriber.onComplete();
            }
        }

        @Override
        public void cancel() {

            done.set(true);
        }
    }
}
