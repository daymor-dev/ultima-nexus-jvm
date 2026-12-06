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

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigureOrder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiCompletionPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiStructuredPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.EmbeddingPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.GovernedPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveAiCompletionPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveAiStructuredPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveEmbeddingPort;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.spring.SpringAiReactiveChatClient;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.spring.SpringAiReactiveEmbeddingClient;

/**
 * Spring Boot auto-configuration that wires the reactive peers of the framework's AI ports.
 *
 * <p>
 * Each reactive client is its own bean with its own {@code @ConditionalOnMissingBean}, so an application that supplies
 * one of them (for example a governed {@link ReactiveEmbeddingPort}) keeps the framework's client for the others.
 * The chat pair, {@link ReactiveAiCompletionPort} and {@link ReactiveAiStructuredPort}, is one bean on purpose: the
 * quota governor wraps the two as a pair, so an application replacing one of them replaces both. Each client runs the
 * blocking port of the same kind, so it is registered only when that port is in the context; this class is ordered
 * after {@link AiAutoConfig}, whose blocking ports the conditions need to see.
 * </p>
 *
 * <p>
 * With the quota governor active the blocking ports in the context are the governed ones, and a governor wraps each
 * reactive client as well. The clients are therefore built over the ungoverned ports ({@link GovernedPort}), so a
 * call passes the governor once, on the path it takes, never twice.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    AiAutoConfig
 * @since  0.9.0
 */
@AutoConfiguration(after = AiAutoConfig.class)
@AutoConfigureOrder(Ordered.LOWEST_PRECEDENCE)
public class AiReactiveAutoConfig {

    /**
     * Registers the reactive chat client (completion and structured) over the blocking chat ports.
     *
     * @param  completion the blocking completion port in the context.
     * @param  structured the blocking structured port in the context.
     * @return            the reactive chat client.
     */
    @Bean
    @ConditionalOnBean({
        AiCompletionPort.class, AiStructuredPort.class
    })
    @ConditionalOnMissingBean({
        ReactiveAiCompletionPort.class, ReactiveAiStructuredPort.class
    })
    public SpringAiReactiveChatClient ultimaNexusAiReactiveChatClient(
        final AiCompletionPort completion, final AiStructuredPort structured) {

        return new SpringAiReactiveChatClient(GovernedPort.ungoverned(completion, AiCompletionPort.class),
            GovernedPort.ungoverned(structured, AiStructuredPort.class));
    }

    /**
     * Registers the reactive embedding client over the blocking embedding port.
     *
     * @param  embedding the blocking embedding port in the context.
     * @return           the reactive embedding client.
     */
    @Bean
    @ConditionalOnBean(EmbeddingPort.class)
    @ConditionalOnMissingBean(ReactiveEmbeddingPort.class)
    public SpringAiReactiveEmbeddingClient ultimaNexusAiReactiveEmbeddingClient(final EmbeddingPort embedding) {

        return new SpringAiReactiveEmbeddingClient(GovernedPort.ungoverned(embedding, EmbeddingPort.class));
    }
}
