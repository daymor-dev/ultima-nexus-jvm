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

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiCompletionPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiStructuredPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.EmbeddingPort;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.spring.SpringAiCompletionClient;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boot-context test proving the AI auto-config registers the Spring
 * AI-backed completion client when a {@link ChatClient.Builder} is present
 * and backs off when the application supplies its own port.
 *
 * @author Malcolm Rozé
 */
class AiAutoConfigTest {

    /** Boot-context runner with a chat client builder and the AI auto-config. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withBean(ChatClient.Builder.class, () -> ChatClient.builder(stubChatModel()))
            .withConfiguration(AutoConfigurations.of(AiAutoConfig.class));

    private static ChatModel stubChatModel() {

        return (final Prompt prompt) -> new ChatResponse(List.of());
    }

    @Test
    void shouldRegisterCompletionClientByDefault() {

        runner.run(context -> assertThat(context.getBean(AiCompletionPort.class))
            .isInstanceOf(SpringAiCompletionClient.class));
    }

    @Test
    void shouldBackOffWhenApplicationDeclaresOwnPort() {

        runner.withUserConfiguration(StubPortConfig.class)
            .run(context -> assertThat(context).hasSingleBean(AiCompletionPort.class).hasBean("stubPort"));
    }

    @Test
    void shouldNotRegisterClientWhenNoChatClientBuilderAvailable() {

        new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(AiAutoConfig.class))
            .run(context -> assertThat(context).hasNotFailed().doesNotHaveBean(AiCompletionPort.class));
    }

    @Test
    void shouldRegisterPortsWhenProviderAutoConfigurationIsProcessedLater() {

        new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(AiAutoConfig.class, zz.fake.FakeModelAutoConfig.class))
            .run(context -> assertThat(context).hasNotFailed()
                .hasSingleBean(AiCompletionPort.class)
                .hasSingleBean(AiStructuredPort.class)
                .hasSingleBean(EmbeddingPort.class));
    }

    @Test
    void shouldMapModelAliasesFromProperties() {

        runner.withPropertyValues("ultima-nexus.ai.models.summarizer=gemini-3.5-flash-lite")
            .run(context -> assertThat(context.getBean(AiProperties.class).models()).containsEntry("summarizer",
                "gemini-3.5-flash-lite"));
    }

    @Configuration
    static class StubPortConfig {

        @Bean
        AiCompletionPort stubPort() {

            return prompt -> "stub";
        }
    }
}
