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

import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigureOrder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiCompletionPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiStructuredPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.EmbeddingPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorStorePort;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.spring.ModelAliases;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.spring.SpringAiCompletionClient;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.spring.SpringAiEmbeddingClient;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.spring.SpringAiVectorStoreClient;

/**
 * Spring Boot auto-configuration that wires the framework's AI ports.
 *
 * <p>
 * Registers the Spring AI-backed completion, structured, embedding, and
 * vector-store ports so a generated {@code @CallAi} adapter has a backend to
 * inject. Each port is provided only when the Spring AI bean it needs is
 * present and no application-supplied port already exists, so a CI stub or a
 * different AI backend transparently takes over by declaring its own port.
 * Retrieval augmentation is wired into the completion client only when
 * {@code ultima-nexus.ai.rag.enabled} is {@code true} and a {@link VectorStore}
 * is available.
 * </p>
 *
 * <p>
 * The {@code @ConditionalOnBean} conditions only see beans registered by
 * auto-configurations processed earlier. Auto-configurations are sorted
 * alphabetically, so this one would run before every
 * {@code org.springframework.ai} model auto-configuration and never match.
 * {@link Ordered#LOWEST_PRECEDENCE} places it after all provider-specific
 * auto-configurations (OpenAI, Ollama, Gemini, ...), which this module cannot
 * enumerate; {@code afterName} additionally names the chat client builder and
 * the Gemini embedding auto-configurations explicitly.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    AiProperties
 * @since  0.9.0
 */
@AutoConfiguration(afterName = {
    "org.springframework.ai.model.chat.client.autoconfigure.ChatClientAutoConfiguration",
    "org.springframework.ai.model.google.genai.autoconfigure.embedding.GoogleGenAiTextEmbeddingAutoConfiguration"
})
@AutoConfigureOrder(Ordered.LOWEST_PRECEDENCE)
@EnableConfigurationProperties(AiProperties.class)
public class AiAutoConfig {

    /**
     * Wires the {@link ChatClient}-backed completion and structured ports
     * when a {@link ChatClient.Builder} is available.
     */
    @AutoConfiguration
    @ConditionalOnClass(ChatClient.class)
    public static class CompletionConfiguration {

        /**
         * Registers the default {@link ChatClient}-backed completion and
         * structured client, augmenting it with the vector store when RAG is
         * enabled and one is present.
         *
         * @param  builder     the auto-configured chat client builder.
         * @param  vectorStore the vector store, present only when one is
         *                     configured.
         * @param  properties  the bound {@code ultima-nexus.ai.*} properties.
         * @return             the default completion / structured client.
         */
        @Bean
        @ConditionalOnBean(ChatClient.Builder.class)
        @ConditionalOnMissingBean({
            AiCompletionPort.class, AiStructuredPort.class
        })
        public SpringAiCompletionClient ultimaNexusAiCompletionClient(
            final ChatClient.Builder builder, final ObjectProvider<VectorStore> vectorStore,
            final AiProperties properties) {

            @Nullable
            VectorStore ragStore = null;

            if (properties.rag().enabled()) {

                ragStore = vectorStore.getIfAvailable();
            }
            return new SpringAiCompletionClient(builder, ragStore, new ModelAliases(properties.models()));
        }
    }

    /**
     * Wires the {@link EmbeddingModel}-backed embedding port when an embedding
     * model is available.
     */
    @AutoConfiguration
    @ConditionalOnClass(EmbeddingModel.class)
    public static class EmbeddingConfiguration {

        /**
         * Registers the default {@link EmbeddingModel}-backed embedding
         * client.
         *
         * @param  embeddingModel the auto-configured embedding model.
         * @param  properties     the bound {@code ultima-nexus.ai.*} properties.
         * @return                the default embedding client.
         */
        @Bean
        @ConditionalOnBean(EmbeddingModel.class)
        @ConditionalOnMissingBean(EmbeddingPort.class)
        public SpringAiEmbeddingClient ultimaNexusAiEmbeddingClient(
            final EmbeddingModel embeddingModel, final AiProperties properties) {

            return new SpringAiEmbeddingClient(embeddingModel, new ModelAliases(properties.models()));
        }
    }

    /**
     * Wires the {@link VectorStore}-backed vector-store port when a vector
     * store is available.
     */
    @AutoConfiguration
    @ConditionalOnClass(VectorStore.class)
    public static class VectorStoreConfiguration {

        /**
         * Registers the default {@link VectorStore}-backed vector-store
         * client.
         *
         * @param  vectorStore the auto-configured vector store.
         * @return             the default vector-store client.
         */
        @Bean
        @ConditionalOnBean(VectorStore.class)
        @ConditionalOnMissingBean(VectorStorePort.class)
        public SpringAiVectorStoreClient ultimaNexusAiVectorStoreClient(final VectorStore vectorStore) {

            return new SpringAiVectorStoreClient(vectorStore);
        }
    }
}
