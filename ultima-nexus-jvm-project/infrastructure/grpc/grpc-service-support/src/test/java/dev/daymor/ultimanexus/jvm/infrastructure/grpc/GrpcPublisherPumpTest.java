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

package dev.daymor.ultimanexus.jvm.infrastructure.grpc;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Flow;
import java.util.concurrent.SubmissionPublisher;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

import io.grpc.StatusRuntimeException;
import io.grpc.stub.ServerCallStreamObserver;
import io.grpc.stub.StreamObserver;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link GrpcPublisherPump}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GrpcPublisherPumpTest {

    /** The entity a failing publisher reports as missing. */
    private static final String ORDER = "Order";

    /** The status code name a missing row is classified as. */
    private static final String NOT_FOUND = "NOT_FOUND";

    /** The identity mapping, for tests that do not care about conversion. */
    private static final Function<String, String> IDENTITY = value -> value;

    /** The first published element. */
    private static final String FIRST_ELEMENT = "first";

    /** The second published element. */
    private static final String SECOND_ELEMENT = "second";

    /** The length of the sample element, asserted after mapping. */
    private static final int SAMPLE_LENGTH = 4;

    /** How long to wait for the publisher's asynchronous delivery. */
    private static final long TERMINATION_TIMEOUT_MILLIS = 2_000L;

    /** How long to sleep between termination polls. */
    private static final long POLL_INTERVAL_MILLIS = 5L;

    /** The single response an acknowledged call answers with. */
    private static final String ACKNOWLEDGED = "acknowledged";

    @Test
    void shouldEmitEveryElementWhenThePublisherCompletes() {

        final RecordingObserver<String> observer = new RecordingObserver<>();

        try (SubmissionPublisher<String> publisher = new SubmissionPublisher<>()) {

            GrpcPublisherPump.stream(publisher, observer, IDENTITY);
            publisher.submit(FIRST_ELEMENT);
            publisher.submit(SECOND_ELEMENT);
        }
        observer.awaitTermination();

        assertThat(observer.received).containsExactly(FIRST_ELEMENT, SECOND_ELEMENT);
        assertThat(observer.completed.get()).isTrue();
    }

    @Test
    void shouldMapEachElementOntoItsResponseWhenStreaming() {

        final RecordingObserver<Integer> observer = new RecordingObserver<>();

        try (SubmissionPublisher<String> publisher = new SubmissionPublisher<>()) {

            GrpcPublisherPump.stream(publisher, observer, String::length);
            publisher.submit("abcd");
        }
        observer.awaitTermination();

        assertThat(observer.received).containsExactly(SAMPLE_LENGTH);
    }

    @Test
    void shouldTranslateFailureIntoStatusWhenThePublisherErrors() {

        final RecordingObserver<String> observer = new RecordingObserver<>();

        GrpcPublisherPump.stream(new FailingPublisher<>(new NotFoundException(ORDER)), observer, IDENTITY);

        // A framework exception must reach the caller as its classified status, not as an opaque error.
        assertThat(observer.error.get()).asInstanceOf(InstanceOfAssertFactories.throwable(StatusRuntimeException.class))
            .extracting(failure -> failure.getStatus().getCode().name())
            .isEqualTo(NOT_FOUND);
        assertThat(observer.completed.get()).isFalse();
    }

    @Test
    void shouldStillDeliverWhenTheCallNeverReportsReady() {

        final List<String> received = new CopyOnWriteArrayList<>();
        final AtomicBoolean completed = new AtomicBoolean();
        final ServerCallStreamObserver<String> observer = neverReadyObserver(received, completed);

        try (SubmissionPublisher<String> publisher = new SubmissionPublisher<>()) {

            GrpcPublisherPump.stream(publisher, observer, IDENTITY);
            publisher.submit(FIRST_ELEMENT);
        }
        awaitCompletion(completed);

        // gRPC buffers a unary response instead of flow controlling it, and its on-ready handler may
        // never fire — gating a unary call on isReady() parks the pump and the server cancels the stream.
        assertThat(received).containsExactly(FIRST_ELEMENT);
        assertThat(completed.get()).isTrue();
    }

    /**
     * Returns a call observer that never reports itself ready, exactly as
     * gRPC behaves for a unary response.
     *
     * @param  received  collects every written message.
     * @param  completed records the call's completion.
     * @return           the stubbed call observer.
     */
    @SuppressWarnings("unchecked")
    private static ServerCallStreamObserver<String> neverReadyObserver(
        final List<String> received, final AtomicBoolean completed) {

        final ServerCallStreamObserver<String> observer = mock(ServerCallStreamObserver.class);
        given(observer.isReady()).willReturn(false);
        willAnswer(invocation -> received.add(invocation.getArgument(0))).given(observer).onNext(any());
        willAnswer(invocation -> completed.compareAndSet(false, true)).given(observer).onCompleted();
        return observer;
    }

    /**
     * Waits until the call terminates.
     *
     * @param completed the flag the observer sets on completion.
     */
    private static void awaitCompletion(final AtomicBoolean completed) {

        final long deadline = System.nanoTime() + TERMINATION_TIMEOUT_MILLIS * 1_000_000L;

        while (!completed.get() && System.nanoTime() < deadline) {

            try {

                Thread.sleep(POLL_INTERVAL_MILLIS);
            } catch (final InterruptedException interrupted) {

                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    @Test
    void shouldStillAnswerOnceWhenThePublisherEmitsNothing() {

        final RecordingObserver<String> observer = new RecordingObserver<>();

        try (SubmissionPublisher<String> publisher = new SubmissionPublisher<>()) {

            GrpcPublisherPump.acknowledge(publisher, observer, () -> ACKNOWLEDGED);
        }
        observer.awaitTermination();

        // A reactive delete publishes Void, but a unary call closed without a message fails with
        // "Completed without a response" — the acknowledgement is what makes the call answerable.
        assertThat(observer.received).containsExactly(ACKNOWLEDGED);
        assertThat(observer.completed.get()).isTrue();
    }

    @Test
    void shouldCompleteWithoutAnyMessageWhenThePublisherIsEmpty() {

        final RecordingObserver<String> observer = new RecordingObserver<>();

        try (SubmissionPublisher<String> publisher = new SubmissionPublisher<>()) {

            GrpcPublisherPump.stream(publisher, observer, IDENTITY);
        }
        observer.awaitTermination();

        // An empty publisher is how a reactive delete reports success — it must not error.
        assertThat(observer.received).isEmpty();
        assertThat(observer.completed.get()).isTrue();
        assertThat(observer.error.get()).isNull();
    }

    @Test
    void shouldAnswerNotFoundWhenUnaryReadCompletesEmpty() {

        final RecordingObserver<String> observer = new RecordingObserver<>();

        try (SubmissionPublisher<String> publisher = new SubmissionPublisher<>()) {

            GrpcPublisherPump.single(publisher, observer, IDENTITY);
        }
        observer.awaitTermination();

        // A row the caller's scope hides completes empty: it must read as absent, not as INTERNAL.
        assertThat(observer.received).isEmpty();
        assertThat(observer.completed.get()).isFalse();
        assertThat(observer.error.get()).asInstanceOf(InstanceOfAssertFactories.throwable(StatusRuntimeException.class))
            .extracting(failure -> failure.getStatus().getCode().name())
            .isEqualTo(NOT_FOUND);
    }

    @Test
    void shouldAnswerElementOfUnaryReadAndComplete() {

        final RecordingObserver<String> observer = new RecordingObserver<>();

        try (SubmissionPublisher<String> publisher = new SubmissionPublisher<>()) {

            GrpcPublisherPump.single(publisher, observer, IDENTITY);
            publisher.submit(FIRST_ELEMENT);
        }
        observer.awaitTermination();

        assertThat(observer.received).containsExactly(FIRST_ELEMENT);
        assertThat(observer.completed.get()).isTrue();
        assertThat(observer.error.get()).isNull();
    }

    @Test
    void shouldTranslateFailureOfUnaryReadIntoItsStatus() {

        final RecordingObserver<String> observer = new RecordingObserver<>();

        GrpcPublisherPump.single(new FailingPublisher<>(new NotFoundException(ORDER)), observer, IDENTITY);

        assertThat(observer.error.get()).asInstanceOf(InstanceOfAssertFactories.throwable(StatusRuntimeException.class))
            .extracting(failure -> failure.getStatus().getCode().name())
            .isEqualTo(NOT_FOUND);
    }

    /**
     * Captures what a procedure wrote, standing in for the transport.
     *
     * @param <T> the message type written.
     */
    private static final class RecordingObserver<T> implements StreamObserver<T> {

        /** How long to wait for the publisher's asynchronous delivery. */
        private static final long TERMINATION_TIMEOUT_MILLIS = 2_000L;

        /** How long to sleep between termination polls. */
        private static final long POLL_INTERVAL_MILLIS = 5L;

        /**
         * Every message written, in order.
         *
         * <p>
         * Concurrent because {@link SubmissionPublisher} delivers on its
         * own executor while the test thread polls for termination — the
         * collection is the hand-off point between the two.
         * </p>
         */
        private final List<T> received = new CopyOnWriteArrayList<>();

        /** Whether the call completed normally. */
        private final AtomicBoolean completed = new AtomicBoolean();

        /** The error the call ended with, when it did. */
        private final AtomicReference<Throwable> error = new AtomicReference<>();

        @Override
        public void onNext(final T value) {

            received.add(value);
        }

        @Override
        public void onError(final Throwable failure) {

            error.set(failure);
        }

        @Override
        public void onCompleted() {

            completed.set(true);
        }

        /**
         * Waits until the call terminates.
         *
         * <p>
         * {@link SubmissionPublisher} delivers on its own executor, so the
         * assertions would otherwise race the delivery.
         * </p>
         */
        void awaitTermination() {

            final long deadline = System.nanoTime() + TERMINATION_TIMEOUT_MILLIS * 1_000_000L;

            while (!completed.get() && error.get() == null && System.nanoTime() < deadline) {

                try {

                    Thread.sleep(POLL_INTERVAL_MILLIS);
                } catch (final InterruptedException interrupted) {

                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }

    /**
     * A publisher that fails its subscriber as soon as it subscribes.
     *
     * @param <T>     the element type never actually published.
     * @param failure the error every subscriber receives.
     */
    private record FailingPublisher<T>(RuntimeException failure) implements Flow.Publisher<T> {

        @Override
        public void subscribe(final Flow.Subscriber<? super T> subscriber) {

            subscriber.onSubscribe(new Flow.Subscription() {

                @Override
                public void request(final long count) {

                    // Demand is irrelevant — this publisher only ever fails.
                }

                @Override
                public void cancel() {

                    // Nothing to release.
                }
            });
            subscriber.onError(failure);
        }
    }
}
