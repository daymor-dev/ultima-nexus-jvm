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

package dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import reactor.util.context.Context;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link ReactorFlow}: the subscriber context survives a crossing that stays on Reactor, and
 * both kinds of foreign end still work.
 */
class ReactorFlowTest {

    /** The context key the tests write above the crossing and read below it. */
    private static final String KEY = "caller";

    /** The value written under {@link #KEY}. */
    private static final String VALUE = "alice";

    /** What the reader reports when the context arrived without {@link #KEY}. */
    private static final String ABSENT = "absent";

    /** How long a foreign subscriber may take to see completion. */
    private static final long AWAIT_SECONDS = 5;

    /** What the second crossing appends, so the test can see it ran. */
    private static final String SUFFIX = "-seen";

    /** The elements the multi-element tests publish. */
    private static final List<Integer> ELEMENTS = List.of(1, 2, 3);

    @Test
    @DisplayName("Should carry the subscriber context when a round trip stays on Reactor")
    void shouldCarryTheSubscriberContextWhenRoundTripStaysOnReactor() {

        final Flow.Publisher<String> port = ReactorFlow.toFlow(contextValue());

        StepVerifier.create(ReactorFlow.toMono(port).contextWrite(Context.of(KEY, VALUE)))
            .expectNext(VALUE)
            .verifyComplete();
    }

    @Test
    @DisplayName("Should lose the subscriber context when crossing through JdkFlowAdapter")
    void shouldLoseTheSubscriberContextWhenCrossingThroughJdkFlowAdapter() {

        final Flow.Publisher<String> port = JdkFlowAdapter.publisherToFlowPublisher(contextValue());

        StepVerifier.create(JdkFlowAdapter.flowPublisherToFlux(port).next().contextWrite(Context.of(KEY, VALUE)))
            .expectNext(ABSENT)
            .verifyComplete();
    }

    @Test
    @DisplayName("Should carry the context through several crossings in a row")
    void shouldCarryTheContextThroughSeveralCrossings() {

        final Flow.Publisher<String> adapter = ReactorFlow.toFlow(contextValue());
        final Flow.Publisher<String> service
            = ReactorFlow.toFlow(ReactorFlow.toFlux(adapter).map(value -> value + SUFFIX));

        StepVerifier.create(ReactorFlow.toFlux(service).contextWrite(Context.of(KEY, VALUE)))
            .expectNext(VALUE + SUFFIX)
            .verifyComplete();
    }

    @Test
    @DisplayName("Should deliver every element to a subscriber that is not Reactor's")
    void shouldDeliverEveryElementToForeignSubscriber() throws InterruptedException {

        final List<Integer> received = new CopyOnWriteArrayList<>();
        final CountDownLatch done = new CountDownLatch(1);

        ReactorFlow.toFlow(Flux.fromIterable(ELEMENTS)).subscribe(new Flow.Subscriber<>() {

            @Override
            public void onSubscribe(final Flow.Subscription subscription) {

                subscription.request(Long.MAX_VALUE);
            }

            @Override
            public void onNext(final Integer item) {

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
        });

        assertThat(done.await(AWAIT_SECONDS, TimeUnit.SECONDS)).isTrue();
        assertThat(received).containsExactlyElementsOf(ELEMENTS);
    }

    @Test
    @DisplayName("Should adapt a publisher that is not Reactor's")
    void shouldAdaptForeignPublisher() {

        StepVerifier.create(ReactorFlow.toFlux(foreignPublisherOf(VALUE))).expectNext(VALUE).verifyComplete();
    }

    @Test
    @DisplayName("Should take only the first element when read as a Mono")
    void shouldTakeOnlyTheFirstElementWhenReadAsMono() {

        StepVerifier.create(ReactorFlow.toMono(ReactorFlow.toFlow(Flux.fromIterable(ELEMENTS))))
            .expectNext(ELEMENTS.getFirst())
            .verifyComplete();
    }

    /**
     * A {@code Flow.Publisher} written against the JDK interface alone.
     *
     * @param  value the single value it emits.
     * @return       a publisher no Reactor type is behind.
     */
    private static Flow.Publisher<String> foreignPublisherOf(final String value) {

        return subscriber -> subscriber.onSubscribe(new SingleValue(subscriber, value));
    }

    private static Mono<String> contextValue() {

        return Mono.deferContextual(context -> Mono.just(context.getOrDefault(KEY, ABSENT)));
    }

    /** Emits one value on the first request, then completes. */
    private static final class SingleValue implements Flow.Subscription {

        /** Who receives the value. */
        private final Flow.Subscriber<? super String> subscriber;

        /** The value emitted. */
        private final String value;

        /** Whether the value was sent or the subscription cancelled. */
        private boolean finished;

        SingleValue(final Flow.Subscriber<? super String> subscriber, final String value) {

            this.subscriber = subscriber;
            this.value = value;
        }

        @Override
        public void request(final long demand) {

            if (!finished) {

                finished = true;
                subscriber.onNext(value);
                subscriber.onComplete();
            }
        }

        @Override
        public void cancel() {

            finished = true;
        }
    }
}
