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

package dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/**
 * Tests for {@link CallBlocking} and its property: a call that never completes fails within the bound, a normal call
 * is untouched.
 */
@DisplayName("CallBlocking")
class CallBlockingTest {

    /** A bound small enough to keep the tests fast. */
    private static final Duration TINY = Duration.ofMillis(100);

    /** The bound as the failure message prints it. */
    private static final String TINY_TEXT = "100ms";

    /** The label the failure names. */
    private static final String WHAT = "the test call";

    /** The seconds the environment test configures. */
    private static final int CONFIGURED = 7;

    /** Nanoseconds in a millisecond. */
    private static final long NANOS_PER_MILLI = 1_000_000L;

    /** The slowest a bounded failure may take, far below any real hang. */
    private static final Duration FAST_ENOUGH = Duration.ofSeconds(4);

    @AfterEach
    void restoreDefault() {

        CallBlocking.resetDefaultTimeout();
    }

    @Test
    void shouldFailWithTheTypedExceptionWhenTheCallNeverCompletes() {

        assertThat(
            Duration.ofMillis(measure(() -> assertThatThrownBy(() -> CallBlocking.await(WHAT, Mono.never(), TINY))
                .isInstanceOf(CallBlockingException.class)
                .hasMessageContaining(WHAT)
                .hasMessageContaining(CallBlocking.TIMEOUT_PROPERTY)
                .hasMessageContaining(TINY_TEXT))))
            .isLessThan(FAST_ENOUGH);
    }

    @Test
    void shouldCarryWhatWasAwaitedAndTheLimitWhenTheCallNeverCompletes() {

        final CallBlockingException failure
            = catchThrowableOfType(CallBlockingException.class, () -> CallBlocking.await(WHAT, Mono.never(), TINY));

        assertThat(failure).extracting(CallBlockingException::what, CallBlockingException::limit)
            .containsExactly(WHAT, TINY);
    }

    @Test
    void shouldReturnTheAnswerWhenTheCallCompletesInTime() {

        assertThat(CallBlocking.await(WHAT, Mono.just("ok"), TINY)).isEqualTo("ok");
    }

    @Test
    void shouldReturnNullWhenTheCallCompletesEmpty() {

        final String result = CallBlocking.await(WHAT, Mono.<String>empty(), TINY);

        assertThat(result).isNull();
    }

    @Test
    void shouldPassAnUpstreamFailureThroughUnchanged() {

        final IllegalArgumentException failure = new IllegalArgumentException("boom");

        assertThatThrownBy(() -> CallBlocking.await(WHAT, Mono.error(failure), TINY)).isSameAs(failure);
    }

    @Test
    void shouldUseTheConfiguredDefaultWhenNoTimeoutIsGiven() {

        CallBlocking.defaultTimeout(TINY);

        assertThatThrownBy(() -> CallBlocking.await(WHAT, Mono.never())).isInstanceOf(CallBlockingException.class);
    }

    @Test
    void shouldDefaultToTwoMinutes() {

        assertThat(CallBlocking.defaultTimeout()).isEqualTo(Duration.ofMinutes(2));
    }

    @Test
    void shouldRejectNonPositiveTimeout() {

        assertThatThrownBy(() -> CallBlocking.await(WHAT, Mono.just(1), Duration.ZERO))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(CallBlocking.TIMEOUT_PROPERTY);
    }

    @Test
    void shouldReadTheDefaultFromTheEnvironment() {

        final StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources()
            .addFirst(new MapPropertySource("test", Map.of(CallBlocking.TIMEOUT_PROPERTY, CONFIGURED + "s")));

        new CallTimeoutEnvironmentPostProcessor().postProcessEnvironment(environment, new SpringApplication());

        assertThat(CallBlocking.defaultTimeout()).isEqualTo(Duration.ofSeconds(CONFIGURED));
    }

    @Test
    void shouldRefuseToBlockOnNonBlockingThreadWithTypedActionableFailure() {

        final Throwable failure = onParallelThread(() -> CallBlocking.await(WHAT, Mono.just("ok"), TINY));

        assertThat(failure).isInstanceOf(BlockingOnNonBlockingThreadException.class)
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining(WHAT)
            .hasMessageContaining("CallBlocking.bounded");
        assertThat(((BlockingOnNonBlockingThreadException) failure).what()).isEqualTo(WHAT);
    }

    @Test
    void shouldNotSubscribeToTheCallWhenRefusingOnNonBlockingThread() {

        final AtomicInteger subscriptions = new AtomicInteger();
        final Mono<String> counted = Mono.just("ok").doOnSubscribe(subscription -> subscriptions.incrementAndGet());

        onParallelThread(() -> CallBlocking.await(WHAT, counted, TINY));

        assertThat(subscriptions).hasValue(0);
    }

    @Test
    void shouldFailTheNonBlockingPathWithTheTypedExceptionWhenTheCallNeverCompletes() {

        StepVerifier.create(CallBlocking.bounded(WHAT, Mono.never(), TINY))
            .expectErrorSatisfies(error -> assertThat(error).isInstanceOf(CallBlockingException.class)
                .hasMessageContaining(WHAT)
                .hasMessageContaining(TINY_TEXT))
            .verify(FAST_ENOUGH);
    }

    @Test
    void shouldPassTheNonBlockingPathThroughWhenTheCallCompletesInTime() {

        StepVerifier.create(CallBlocking.bounded(WHAT, Mono.just("ok"))).expectNext("ok").verifyComplete();
    }

    @Test
    void shouldStillBoundTheBlockingWaitOnVirtualThread() throws InterruptedException {

        final AtomicReference<Throwable> seen = new AtomicReference<>();
        final Thread virtual = Thread.ofVirtual().start(() -> {

            try {

                CallBlocking.await(WHAT, Mono.never(), TINY);
            } catch (final CallBlockingException timedOut) {

                seen.set(timedOut);
            }
        });

        virtual.join(FAST_ENOUGH);
        assertThat(seen.get()).isInstanceOf(CallBlockingException.class);
    }

    @Test
    void shouldStillBoundTheBlockingWaitOnBoundedElasticThread() {

        final Throwable failure = on(Schedulers.boundedElastic(), () -> CallBlocking.await(WHAT, Mono.never(), TINY));

        assertThat(failure).isInstanceOf(CallBlockingException.class);
    }

    private static @Nullable Throwable onParallelThread(final Runnable action) {

        return on(Schedulers.parallel(), action);
    }

    // Runs the action on a thread of the scheduler and returns what it threw, or null.
    private static @Nullable Throwable on(final Scheduler scheduler, final Runnable action) {

        return Mono.fromRunnable(action)
            .subscribeOn(scheduler)
            .then(Mono.<Throwable>empty())
            .onErrorResume(Mono::just)
            .block(FAST_ENOUGH);
    }

    private static long measure(final Runnable action) {

        final long start = System.nanoTime();

        action.run();
        return (System.nanoTime() - start) / NANOS_PER_MILLI;
    }
}
