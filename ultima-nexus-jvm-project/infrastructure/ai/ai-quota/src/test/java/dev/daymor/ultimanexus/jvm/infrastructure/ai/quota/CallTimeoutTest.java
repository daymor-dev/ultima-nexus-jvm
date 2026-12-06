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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.quota;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicInteger;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiPrompt;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiStructuredPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.EmbeddingPort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.BlockingOnNonBlockingThreadException;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.CallBlocking;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.CallBlockingException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * A provider that never answers must not pin the calling thread: every blocking bridge fails with a
 * {@link CallBlockingException} within the call timeout, and a normal call is unchanged.
 */
@DisplayName("Call timeout of the blocking AI bridges")
class CallTimeoutTest {

    /** A bound small enough to keep the tests fast. */
    private static final Duration TINY = Duration.ofMillis(200);

    /** The model id. */
    private static final String MODEL = "m";

    /** The user text. */
    private static final String HELLO = "hello";

    /** Requests a minute fast enough that spacing never matters. */
    private static final int FAST_RPM = 6000;

    /** Tokens a minute no test reaches. */
    private static final long BIG_TPM = 1_000_000L;

    /** Requests a day no test reaches. */
    private static final int PLENTY = 10;

    /** The longest wait a call tolerates, in seconds. */
    private static final int MAX_WAIT_SECONDS = 5;

    /** Seconds a scheduled action may take. */
    private static final long FINISH_SECONDS = 5;

    /** A normal answer. */
    private static final String FINE = "fine";

    /** An answer that comes too late. */
    private static final String LATE = "late";

    /** Released at the end so a stuck stub thread does not outlive the test. */
    private final CountDownLatch never = new CountDownLatch(1);

    /** The governor-backed runner. */
    private GovernedCalls calls;

    @BeforeEach
    void setUp() {

        final ModelLimits model = new ModelLimits(MODEL, FAST_RPM, BIG_TPM, PLENTY, true, true, false);
        final AiQuotaGovernor governor = new AiQuotaGovernor(
            new QuotaPolicy(List.of(model), model, 1.0, Duration.ofSeconds(MAX_WAIT_SECONDS), Duration.ofSeconds(1),
                ZoneId.of("UTC")),
            new InMemoryAiUsageLedger(), new MutableClock(Instant.parse("2026-10-12T19:00:00Z")));

        calls = new GovernedCalls(governor, AiFallback.none());
    }

    @AfterEach
    void release() {

        never.countDown();
        CallBlocking.resetDefaultTimeout();
    }

    @Test
    void shouldFailTheChatPortWhenTheProviderNeverAnswers() {

        final GovernedChatPort port = new GovernedChatPort(calls, this::hang, new HangingStructured(), TINY);

        assertThatThrownBy(() -> port.complete(AiPrompt.of(MODEL, HELLO))).isInstanceOf(CallBlockingException.class);
    }

    @Test
    void shouldFailTheStructuredCallWhenTheProviderNeverAnswers() {

        final GovernedChatPort port = new GovernedChatPort(calls, this::hang, new HangingStructured(), TINY);

        assertThatThrownBy(() -> port.complete(AiPrompt.of(MODEL, HELLO), String.class))
            .isInstanceOf(CallBlockingException.class);
    }

    @Test
    void shouldFailTheEmbeddingPortWhenTheProviderNeverAnswers() {

        final EmbeddingPort stuck = text -> {

            await();
            return new float[0];
        };
        final GovernedEmbeddingPort port = new GovernedEmbeddingPort(calls, stuck, TINY);

        assertThatThrownBy(() -> port.embed("x")).isInstanceOf(CallBlockingException.class);
    }

    @Test
    void shouldUseTheConfiguredDefaultWhenNoTimeoutIsPassed() {

        CallBlocking.defaultTimeout(TINY);

        final GovernedChatPort port = new GovernedChatPort(calls, this::hang, new HangingStructured());

        assertThatThrownBy(() -> port.complete(AiPrompt.of(MODEL, HELLO))).isInstanceOf(CallBlockingException.class);
    }

    @Test
    void shouldFailTheReactiveBridgeWhenThePublisherNeverCompletes() {

        final Flow.Publisher<String> silent = subscriber -> {

            // never signals
        };

        assertThatThrownBy(() -> ReactiveCalls.first(silent, TINY)).isInstanceOf(CallBlockingException.class);
    }

    @Test
    void shouldStillCompleteNormally() {

        final GovernedChatPort port = new GovernedChatPort(calls, prompt -> FINE, new HangingStructured(), TINY);

        assertThat(port.complete(AiPrompt.of(MODEL, HELLO))).isEqualTo(FINE);
    }

    @Test
    void shouldStillEmbedNormally() {

        final GovernedEmbeddingPort embedding = new GovernedEmbeddingPort(calls, text -> new float[] {
            1f
        }, TINY);

        assertThat(embedding.embed("x")).containsExactly(1f);
    }

    @Test
    void shouldStillTakeTheFirstReactiveElementNormally() {

        assertThat(ReactiveCalls.first(JdkFlowAdapter.publisherToFlowPublisher(Mono.just(FINE)), TINY)).isEqualTo(FINE);
    }

    @Test
    void shouldRefuseTheBlockingPortsOnNonBlockingThreadWithoutCallingTheProvider() {

        final AtomicInteger providerCalls = new AtomicInteger();
        final GovernedChatPort chat = new GovernedChatPort(calls, prompt -> {

            providerCalls.incrementAndGet();
            return FINE;
        }, new HangingStructured(), TINY);
        final GovernedEmbeddingPort embedding = new GovernedEmbeddingPort(calls, text -> {

            providerCalls.incrementAndGet();
            return new float[0];
        }, TINY);
        final Flow.Publisher<String> publisher = JdkFlowAdapter.publisherToFlowPublisher(Mono.just(FINE));

        assertThat(onParallelThread(() -> chat.complete(AiPrompt.of(MODEL, HELLO))))
            .isInstanceOf(BlockingOnNonBlockingThreadException.class);
        assertThat(onParallelThread(() -> chat.complete(AiPrompt.of(MODEL, HELLO), String.class)))
            .isInstanceOf(BlockingOnNonBlockingThreadException.class);
        assertThat(onParallelThread(() -> embedding.embed("x")))
            .isInstanceOf(BlockingOnNonBlockingThreadException.class);
        assertThat(onParallelThread(() -> ReactiveCalls.first(publisher, TINY)))
            .isInstanceOf(BlockingOnNonBlockingThreadException.class);
        assertThat(providerCalls).hasValue(0);
    }

    @Test
    void shouldStillTimeOutTheChatPortOnBoundedElasticThread() {

        final GovernedChatPort port = new GovernedChatPort(calls, this::hang, new HangingStructured(), TINY);

        assertThat(on(Schedulers.boundedElastic(), () -> port.complete(AiPrompt.of(MODEL, HELLO))))
            .isInstanceOf(CallBlockingException.class);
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

    private String hang(final AiPrompt ignored) {

        await();
        return LATE;
    }

    private void await() {

        try {

            never.await();
        } catch (final InterruptedException interrupted) {

            Thread.currentThread().interrupt();
        }
    }

    /** A structured stub that never answers. */
    private final class HangingStructured implements AiStructuredPort {

        @Override
        public <T> T complete(final AiPrompt prompt, final Class<T> type) {

            await();
            return type.cast(LATE);
        }
    }
}
