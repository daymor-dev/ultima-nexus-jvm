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

import java.util.List;
import java.util.concurrent.Flow;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiCompletionPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiPrompt;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiResponse;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiStructuredPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.EmbeddingPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.GovernedPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveAiCompletionPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveAiStructuredPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveEmbeddingPort;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Proves a bean implementing several AI ports keeps every one of them governed.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GovernedPortsPostProcessorTest {

    /** A governor whose every model is already spent, so any governed call is refused before reaching the bean. */
    private static final String[] SPENT = {
        "ultima-nexus.ai.quota.enabled=true", "ultima-nexus.ai.quota.chat-models[0].id=only",
        "ultima-nexus.ai.quota.chat-models[0].rpd=0", "ultima-nexus.ai.quota.embedding.rpd=0"
    };

    /** The text every call carries. */
    private static final String HELLO = "hello";

    /** The name the adapter reports. */
    private static final String NAME = "adapter";

    /** The runner. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(AiQuotaAutoConfig.class))
            .withPropertyValues(SPENT);

    @Test
    void shouldGovernEveryPortOfBlockingBeanWhenItImplementsChatAndEmbeddings() {

        runner.withBean(BlockingAdapter.class, BlockingAdapter::new).run(context -> {

            final AiCompletionPort completion = context.getBean(AiCompletionPort.class);
            final AiStructuredPort structured = context.getBean(AiStructuredPort.class);
            final EmbeddingPort embedding = context.getBean(EmbeddingPort.class);
            final AiPrompt prompt = AiPrompt.of("m", HELLO);

            assertThat(context.getBeansOfType(AiCompletionPort.class)).hasSize(1);
            assertThatThrownBy(() -> completion.complete(prompt)).isInstanceOf(QuotaExhausted.class);
            assertThatThrownBy(() -> structured.complete(prompt, String.class)).isInstanceOf(QuotaExhausted.class);
            assertThatThrownBy(() -> embedding.embed(HELLO)).isInstanceOf(QuotaExhausted.class);
        });
    }

    @Test
    void shouldGovernEveryPortOfReactiveBeanWhenItImplementsChatAndEmbeddings() {

        runner.withBean(ReactiveAdapter.class, ReactiveAdapter::new).run(context -> {

            final ReactiveAiCompletionPort completion = context.getBean(ReactiveAiCompletionPort.class);
            final ReactiveAiStructuredPort structured = context.getBean(ReactiveAiStructuredPort.class);
            final ReactiveEmbeddingPort embedding = context.getBean(ReactiveEmbeddingPort.class);
            final AiPrompt prompt = AiPrompt.of("m", HELLO);

            assertThatThrownBy(() -> block(completion.complete(prompt))).isInstanceOf(QuotaExhausted.class);
            assertThatThrownBy(() -> block(structured.complete(prompt, String.class)))
                .isInstanceOf(QuotaExhausted.class);
            assertThatThrownBy(() -> block(embedding.embedAll(null, List.of(HELLO))))
                .isInstanceOf(QuotaExhausted.class);
        });
    }

    @Test
    void shouldKeepTheOtherInterfacesOfTheBeanWhenItIsGoverned() {

        runner.withBean(BlockingAdapter.class, BlockingAdapter::new).run(context -> {

            final Named named = (Named) context.getBean(EmbeddingPort.class);

            assertThat(named.name()).isEqualTo(NAME);
        });
    }

    @Test
    void shouldNotWrapTheGovernedBeanTwiceWhenItIsProcessedAgain() {

        runner.withBean(BlockingAdapter.class, BlockingAdapter::new).run(context -> {

            final EmbeddingPort once = context.getBean(EmbeddingPort.class);
            final BeanPostProcessor processor = context.getBean("ultimaNexusGovernedAiPorts", BeanPostProcessor.class);

            assertThat(processor.postProcessAfterInitialization(once, "again")).isSameAs(once);
        });
    }

    @Test
    void shouldHandBackTheRawBeanBehindTheProxyOfMultiInterfaceBean() {

        runner.withBean(BlockingAdapter.class, BlockingAdapter::new).run(context -> {

            assertThat(GovernedPort.ungoverned(context.getBean(AiCompletionPort.class), AiCompletionPort.class))
                .isInstanceOf(BlockingAdapter.class);
            assertThat(GovernedPort.ungoverned(context.getBean(EmbeddingPort.class), EmbeddingPort.class))
                .isInstanceOf(BlockingAdapter.class);
            assertThatThrownBy(
                () -> ((GovernedPort) context.getBean(EmbeddingPort.class)).ungoverned(ReactiveEmbeddingPort.class))
                .isInstanceOf(IllegalArgumentException.class);
        });
    }

    private static <T> T block(final Flow.Publisher<T> publisher) {

        return JdkFlowAdapter.flowPublisherToFlux(publisher).blockFirst();
    }

    /** Names a bean, to prove interfaces beyond the AI ports survive. */
    public interface Named {

        /**
         * Returns the name.
         *
         * @return the name.
         */
        String name();
    }

    static final class BlockingAdapter implements AiCompletionPort, AiStructuredPort, EmbeddingPort, Named {

        @Override
        public String complete(final AiPrompt prompt) {

            return "raw";
        }

        @Override
        public <T> T complete(final AiPrompt prompt, final Class<T> type) {

            throw new UnsupportedOperationException();
        }

        @Override
        public float[] embed(final String text) {

            return new float[0];
        }

        @Override
        public String name() {

            return NAME;
        }
    }

    static final class ReactiveAdapter
        implements ReactiveAiCompletionPort, ReactiveAiStructuredPort, ReactiveEmbeddingPort {

        @Override
        public Flow.Publisher<String> complete(final AiPrompt prompt) {

            return JdkFlowAdapter.publisherToFlowPublisher(Mono.just("raw"));
        }

        @Override
        public <T> Flow.Publisher<AiResponse<T>> complete(final AiPrompt prompt, final Class<T> type) {

            throw new UnsupportedOperationException();
        }

        @Override
        public Flow.Publisher<AiResponse<List<float[]>>> embedAll(final String model, final List<String> texts) {

            return JdkFlowAdapter.publisherToFlowPublisher(Mono.just(AiResponse.unmetered(List.of(new float[0]))));
        }
    }
}
