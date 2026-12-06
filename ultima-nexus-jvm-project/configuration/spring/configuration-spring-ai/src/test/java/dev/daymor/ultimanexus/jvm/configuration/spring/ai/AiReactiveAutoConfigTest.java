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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai;

import java.util.List;
import java.util.concurrent.Flow;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiPrompt;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiResponse;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveAiCompletionPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveAiStructuredPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveEmbeddingPort;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.spring.SpringAiReactiveChatClient;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.spring.SpringAiReactiveEmbeddingClient;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boot-context test proving each reactive AI port is decided on its own: an application that supplies one reactive
 * port keeps the framework's client for the others, and one that supplies none gets all three.
 *
 * @author Malcolm Rozé
 */
class AiReactiveAutoConfigTest {

    /** Context runner with a chat client builder and an embedding model, as a model starter provides them. */
    private final ApplicationContextRunner runner = new ApplicationContextRunner().withConfiguration(
        AutoConfigurations.of(AiAutoConfig.class, AiReactiveAutoConfig.class, zz.fake.FakeModelAutoConfig.class));

    @Test
    void shouldRegisterAllThreeReactivePortsWhenApplicationProvidesNone() {

        runner.run(context -> assertThat(context).hasNotFailed()
            .getBean(ReactiveAiCompletionPort.class)
            .isInstanceOf(SpringAiReactiveChatClient.class)
            .isSameAs(context.getBean(ReactiveAiStructuredPort.class)));
        runner.run(context -> assertThat(context.getBean(ReactiveEmbeddingPort.class))
            .isInstanceOf(SpringAiReactiveEmbeddingClient.class));
    }

    @Test
    void shouldKeepFrameworkChatPortsWhenApplicationProvidesOnlyEmbeddings() {

        runner.withUserConfiguration(OwnEmbeddingsConfig.class)
            .run(context -> assertThat(context).hasNotFailed()
                .hasSingleBean(ReactiveEmbeddingPort.class)
                .hasBean("ownEmbeddings")
                .getBean(ReactiveAiCompletionPort.class)
                .isInstanceOf(SpringAiReactiveChatClient.class));
    }

    @Test
    void shouldKeepFrameworkChatStructuredPortWhenApplicationProvidesOnlyEmbeddings() {

        runner.withUserConfiguration(OwnEmbeddingsConfig.class)
            .run(context -> assertThat(context.getBean(ReactiveAiStructuredPort.class))
                .isInstanceOf(SpringAiReactiveChatClient.class));
    }

    @Test
    void shouldKeepFrameworkEmbeddingsWhenApplicationProvidesOnlyChatPorts() {

        runner.withUserConfiguration(OwnChatConfig.class)
            .run(context -> assertThat(context).hasNotFailed()
                .hasBean("ownChat")
                .doesNotHaveBean(SpringAiReactiveChatClient.class)
                .getBean(ReactiveEmbeddingPort.class)
                .isInstanceOf(SpringAiReactiveEmbeddingClient.class));
    }

    @Test
    void shouldRegisterNoReactiveClientWhenApplicationProvidesAllThree() {

        runner.withUserConfiguration(OwnChatConfig.class, OwnEmbeddingsConfig.class)
            .run(context -> assertThat(context).hasNotFailed()
                .doesNotHaveBean(SpringAiReactiveChatClient.class)
                .doesNotHaveBean(SpringAiReactiveEmbeddingClient.class)
                .hasSingleBean(ReactiveEmbeddingPort.class)
                .hasSingleBean(ReactiveAiCompletionPort.class)
                .hasSingleBean(ReactiveAiStructuredPort.class));
    }

    @Test
    void shouldRegisterOnlyChatPortsWhenNoEmbeddingModelIsAvailable() {

        new ApplicationContextRunner()
            .withBean(ChatClient.Builder.class, () -> ChatClient.builder(prompt -> new ChatResponse(List.of())))
            .withConfiguration(AutoConfigurations.of(AiAutoConfig.class, AiReactiveAutoConfig.class))
            .run(context -> assertThat(context).hasNotFailed()
                .hasSingleBean(SpringAiReactiveChatClient.class)
                .doesNotHaveBean(ReactiveEmbeddingPort.class));
    }

    /** An application that supplies its own reactive embedding port, as a governed adapter would. */
    @Configuration
    static class OwnEmbeddingsConfig {

        @Bean
        ReactiveEmbeddingPort ownEmbeddings() {

            return (model, texts) -> subscriber -> {};
        }
    }

    /** An application that supplies its own reactive chat pair in one bean. */
    @Configuration
    static class OwnChatConfig {

        @Bean
        OwnChat ownChat() {

            return new OwnChat();
        }
    }

    /** A reactive completion and structured adapter that never answers. */
    static final class OwnChat implements ReactiveAiCompletionPort, ReactiveAiStructuredPort {

        @Override
        public Flow.Publisher<String> complete(final AiPrompt prompt) {

            return subscriber -> {};
        }

        @Override
        public <T> Flow.Publisher<AiResponse<T>> complete(final AiPrompt prompt, final Class<T> type) {

            return subscriber -> {};
        }
    }
}
