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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.BlockingOnNonBlockingThreadException;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.CallBlocking;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.CallBlockingException;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests for {@link ReactiveFrontendBridge}: a publisher that never completes fails within the bound, a normal one is
 * unchanged.
 */
@DisplayName("ReactiveFrontendBridge")
class ReactiveFrontendBridgeTest {

    /** A bound small enough to keep the tests fast. */
    private static final Duration TINY = Duration.ofMillis(100);

    /** Seconds a scheduled action may take. */
    private static final long FINISH_SECONDS = 5;

    @AfterEach
    void restoreDefault() {

        CallBlocking.resetDefaultTimeout();
    }

    @Test
    void shouldFailCollectWhenThePublisherNeverCompletes() {

        assertThatThrownBy(() -> ReactiveFrontendBridge.collect(ReactorFlow.toFlow(Flux.never()), TINY))
            .isInstanceOf(CallBlockingException.class);
    }

    @Test
    void shouldFailAwaitWhenThePublisherNeverCompletes() {

        assertThatThrownBy(() -> ReactiveFrontendBridge.await(ReactorFlow.toFlow(Mono.never()), TINY))
            .isInstanceOf(CallBlockingException.class);
    }

    @Test
    void shouldFailAwaitCompletionWhenThePublisherNeverCompletes() {

        assertThatThrownBy(() -> ReactiveFrontendBridge.awaitCompletion(ReactorFlow.toFlow(Mono.never()), TINY))
            .isInstanceOf(CallBlockingException.class);
    }

    @Test
    void shouldUseTheConfiguredDefaultWhenNoTimeoutIsPassed() {

        CallBlocking.defaultTimeout(TINY);

        assertThatThrownBy(() -> ReactiveFrontendBridge.await(ReactorFlow.toFlow(Mono.never())))
            .isInstanceOf(CallBlockingException.class);
    }

    @Test
    void shouldStillCollectNormally() {

        assertThat(ReactiveFrontendBridge.collect(ReactorFlow.toFlow(Flux.just(1, 2)))).isEqualTo(List.of(1, 2));
    }

    @Test
    void shouldStillAwaitNormally() {

        assertThat(ReactiveFrontendBridge.await(ReactorFlow.toFlow(Mono.just("x")))).isEqualTo("x");
    }

    @Test
    void shouldStillAwaitAnEmptyPublisher() {

        final String result = ReactiveFrontendBridge.await(ReactorFlow.toFlow(Mono.<String>empty()));

        assertThat(result).isNull();
    }

    @Test
    void shouldStillAwaitCompletion() {

        assertThatCode(() -> ReactiveFrontendBridge.awaitCompletion(ReactorFlow.toFlow(Mono.empty())))
            .doesNotThrowAnyException();
    }

    @Test
    void shouldRefuseEveryMethodOnNonBlockingThreadWithoutSubscribing() {

        final AtomicInteger subscriptions = new AtomicInteger();
        final Mono<String> counted = Mono.just("x").doOnSubscribe(subscription -> subscriptions.incrementAndGet());

        assertThat(onParallelThread(() -> ReactiveFrontendBridge.collect(ReactorFlow.toFlow(counted))))
            .isInstanceOf(BlockingOnNonBlockingThreadException.class);
        assertThat(onParallelThread(() -> ReactiveFrontendBridge.await(ReactorFlow.toFlow(counted))))
            .isInstanceOf(BlockingOnNonBlockingThreadException.class);
        assertThat(onParallelThread(() -> ReactiveFrontendBridge.awaitCompletion(ReactorFlow.toFlow(counted))))
            .isInstanceOf(BlockingOnNonBlockingThreadException.class);
        assertThat(subscriptions).hasValue(0);
    }

    @Test
    void shouldWorkOnBoundedElasticThread() {

        final AtomicReference<Object> answer = new AtomicReference<>();

        assertThat(on(Schedulers.boundedElastic(),
            () -> answer.set(ReactiveFrontendBridge.await(ReactorFlow.toFlow(Mono.just("x")))))).isNull();
        assertThat(answer.get()).isEqualTo("x");
    }

    private static @Nullable Throwable onParallelThread(final Runnable action) {

        return on(Schedulers.parallel(), action);
    }

    private static @Nullable Throwable on(final Scheduler scheduler, final Runnable action) {

        return Mono.fromRunnable(action)
            .subscribeOn(scheduler)
            .then(Mono.<Throwable>empty())
            .onErrorResume(Mono::just)
            .block(Duration.ofSeconds(FINISH_SECONDS));
    }
}
