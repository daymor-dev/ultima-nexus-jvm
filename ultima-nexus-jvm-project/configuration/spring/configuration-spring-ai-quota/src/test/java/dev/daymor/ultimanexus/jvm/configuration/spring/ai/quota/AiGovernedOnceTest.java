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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.quota;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import reactor.adapter.JdkFlowAdapter;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiCompletionPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiPrompt;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiStructuredPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiUnavailable;
import dev.daymor.ultimanexus.jvm.application.contract.ai.EmbeddingPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveAiCompletionPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveAiStructuredPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveEmbeddingPort;
import dev.daymor.ultimanexus.jvm.configuration.spring.ai.AiAutoConfig;
import dev.daymor.ultimanexus.jvm.configuration.spring.ai.AiReactiveAutoConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.AiKind;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.AiUsageLedger;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.GovernedChatPort;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.GovernedEmbeddingPort;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.GovernedReactiveChatPort;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.GovernedReactiveEmbeddingPort;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

/**
 * Boot-context test proving every AI call is governed exactly once on every path: the full chain of framework
 * auto-configurations over a counting provider and a counting ledger, with the quota governor active.
 *
 * <p>
 * The reactive clients are built over blocking ports, which the governor wraps too, so a reactive call that runs the
 * governor twice would count two admissions and two settlements for one provider request. Each test counts what one
 * call causes, and that no call reaches the provider without an admission.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AiGovernedOnceTest {

    /** The one model of the chain. */
    private static final String ONLY = "only";

    /** The prompt of every call; the governor replaces its model. */
    private static final AiPrompt PROMPT = AiPrompt.of("chain", "hi");

    /** The label of an assertion on the provider requests. */
    private static final String PROVIDER_REQUESTS = "provider requests";

    /** The requests a minute every test allows, so spacing never matters. */
    private static final int RATE = 6000;

    /** The wait for a reactive answer. */
    private static final Duration WAIT = Duration.ofSeconds(10);

    /** A comfortable quota: neither the rates nor the daily cap is reached. */
    private static final String[] ROOMY = quota(1000);

    /**
     * A daily cap of two requests, which the safety margin of 0.9 turns into one admission, for chat and embeddings.
     */
    private static final String[] ONE_ADMISSION = quota(2);

    /** The provider the calls end at. */
    private final CountingProvider provider = new CountingProvider();

    /** The ledger that counts what the governor admits and settles. */
    private final CountingLedger ledger = new CountingLedger();

    /** The full chain of framework auto-configurations over the fakes, with the counting ledger of the test. */
    private final ApplicationContextRunner runner = runnerOver(ledger);

    @Test
    void shouldGovernEachPortBeanExactlyOnce() {

        runner.withPropertyValues(ROOMY).run(context -> {

            assertThat(context).hasNotFailed();
            assertThat(context.getBean(AiCompletionPort.class)).isInstanceOf(GovernedChatPort.class);
            assertThat(context.getBean(AiStructuredPort.class)).isInstanceOf(GovernedChatPort.class);
            assertThat(context.getBean(EmbeddingPort.class)).isInstanceOf(GovernedEmbeddingPort.class);
            assertThat(context.getBean(ReactiveAiCompletionPort.class)).isInstanceOf(GovernedReactiveChatPort.class);
            assertThat(context.getBean(ReactiveAiStructuredPort.class)).isInstanceOf(GovernedReactiveChatPort.class);
            assertThat(context.getBean(ReactiveEmbeddingPort.class)).isInstanceOf(GovernedReactiveEmbeddingPort.class);
        });
    }

    @Test
    void shouldAdmitAndSettleOnceForOneBlockingCompletion() {

        runner.withPropertyValues(ROOMY).run(context -> {

            context.getBean(AiCompletionPort.class).complete(PROMPT);

            assertOnce(AiKind.COMPLETION, provider.chatRequests);
        });
    }

    @Test
    void shouldAdmitAndSettleOnceForOneBlockingStructuredCall() {

        runner.withPropertyValues(ROOMY).run(context -> {

            context.getBean(AiStructuredPort.class).complete(PROMPT, Verdict.class);

            assertOnce(AiKind.COMPLETION, provider.chatRequests);
        });
    }

    @Test
    void shouldAdmitOnceForOneBlockingEmbedding() {

        runner.withPropertyValues(ROOMY).run(context -> {

            context.getBean(EmbeddingPort.class).embedAll(null, List.of("a"));

            assertOnce(AiKind.EMBEDDING, provider.embeddingRequests);
        });
    }

    @Test
    void shouldAdmitAndSettleOnceForOneReactiveCompletion() {

        runner.withPropertyValues(ROOMY).run(context -> {

            first(context.getBean(ReactiveAiCompletionPort.class).complete(PROMPT));

            assertOnce(AiKind.COMPLETION, provider.chatRequests);
        });
    }

    @Test
    void shouldAdmitAndSettleOnceForOneReactiveStructuredCall() {

        runner.withPropertyValues(ROOMY).run(context -> {

            first(context.getBean(ReactiveAiStructuredPort.class).complete(PROMPT, Verdict.class));

            assertOnce(AiKind.COMPLETION, provider.chatRequests);
        });
    }

    @Test
    void shouldAdmitOnceForOneReactiveEmbedding() {

        runner.withPropertyValues(ROOMY).run(context -> {

            first(context.getBean(ReactiveEmbeddingPort.class).embedAll(null, List.of("a")));

            assertOnce(AiKind.EMBEDDING, provider.embeddingRequests);
        });
    }

    @Test
    void shouldSettleProviderTokensOfReactiveCompletion() {

        runner.withPropertyValues(ROOMY).run(context -> {

            first(context.getBean(ReactiveAiCompletionPort.class).complete(PROMPT));

            assertThat(ledger.held.get()).as("tokens the ledger holds after the settlement")
                .isEqualTo(CountingProvider.CHAT_TOKENS);
        });
    }

    @Test
    void shouldSignalUnavailableOnBothStacksWithoutReachingTheProviderWhenNoModelCanAnswerStructured() {

        runnerOver(new CountingLedger()).withPropertyValues(ROOMY)
            .withPropertyValues("ultima-nexus.ai.quota.chat-models[0].structured-output=false")
            .run(context -> {

                assertThat(isRefusedWith(AiUnavailable.class,
                    () -> context.getBean(AiStructuredPort.class).complete(PROMPT, Verdict.class))).isTrue();
                assertThat(isRefusedWith(AiUnavailable.class,
                    () -> first(context.getBean(ReactiveAiStructuredPort.class).complete(PROMPT, Verdict.class))))
                    .isTrue();
                assertThat(provider.chatRequests.get()).as(PROVIDER_REQUESTS).isZero();
            });
    }

    @Test
    void shouldRefuseTheSecondCallOnEveryPathWithoutReachingTheProvider() {

        final List<Consumer<AssertableApplicationContext>> paths
            = List.of(context -> context.getBean(AiCompletionPort.class).complete(PROMPT),
                context -> context.getBean(AiStructuredPort.class).complete(PROMPT, Verdict.class),
                context -> context.getBean(EmbeddingPort.class).embedAll(null, List.of("a")),
                context -> first(context.getBean(ReactiveAiCompletionPort.class).complete(PROMPT)),
                context -> first(context.getBean(ReactiveAiStructuredPort.class).complete(PROMPT, Verdict.class)),
                context -> first(context.getBean(ReactiveEmbeddingPort.class).embedAll(null, List.of("a"))));

        paths.forEach(this::assertSecondCallRefused);
    }

    private void assertSecondCallRefused(final Consumer<AssertableApplicationContext> path) {

        provider.chatRequests.set(0);
        provider.embeddingRequests.set(0);

        runnerOver(new CountingLedger()).withPropertyValues(ONE_ADMISSION).run(context -> {

            path.accept(context);
            final int reached = provider.chatRequests.get() + provider.embeddingRequests.get();

            assertThat(reached).as("provider requests after the first, admitted call").isEqualTo(1);
            assertThat(isRefusedWith(QuotaExhausted.class, () -> path.accept(context)))
                .as("the second call is refused by the quota")
                .isTrue();
            assertThat(provider.chatRequests.get() + provider.embeddingRequests.get())
                .as("provider requests after the refusal")
                .isEqualTo(reached);
        });
    }

    private static String[] quota(final int perDay) {

        return new String[] {
            "ultima-nexus.ai.quota.enabled=true", "ultima-nexus.ai.quota.chat-models[0].id=" + ONLY,
            "ultima-nexus.ai.quota.chat-models[0].rpm=" + RATE, "ultima-nexus.ai.quota.chat-models[0].rpd=" + perDay,
            "ultima-nexus.ai.quota.embedding.rpm=" + RATE, "ultima-nexus.ai.quota.embedding.rpd=" + perDay
        };
    }

    private ApplicationContextRunner runnerOver(final AiUsageLedger counters) {

        return new ApplicationContextRunner()
            .withConfiguration(
                AutoConfigurations.of(AiAutoConfig.class, AiReactiveAutoConfig.class, AiQuotaAutoConfig.class))
            .withBean(ChatClient.Builder.class, () -> ChatClient.builder(provider.chatModel()))
            .withBean(EmbeddingModel.class, provider::embeddingModel)
            .withBean(AiUsageLedger.class, () -> counters);
    }

    private static boolean isRefusedWith(final Class<? extends Throwable> refusal, final Runnable call) {

        for (Throwable cause = catchThrowable(call::run); cause != null; cause = cause.getCause()) {

            if (refusal.isInstance(cause)) {

                return true;
            }
        }
        return false;
    }

    private void assertOnce(final AiKind kind, final AtomicInteger providerRequests) {

        assertThat(providerRequests.get()).as(PROVIDER_REQUESTS).isEqualTo(1);
        assertThat(ledger.admissions.get()).as("admissions").isEqualTo(1);

        if (kind == AiKind.COMPLETION) {

            assertThat(ledger.settlements.get()).as("settlements").isEqualTo(1);
        }
    }

    private static <T> T first(final Flow.Publisher<T> publisher) {

        return JdkFlowAdapter.flowPublisherToFlux(publisher).next().block(WAIT);
    }

    /**
     * The typed answer the fake provider returns.
     *
     * @param label the verdict.
     */
    record Verdict(String label) {}
}
