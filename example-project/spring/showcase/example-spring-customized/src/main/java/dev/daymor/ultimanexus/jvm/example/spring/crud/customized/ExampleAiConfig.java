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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiCompletionPort;

/**
 * Supplies a deterministic {@link AiCompletionPort} for the example so the
 * {@code @CallAi} entities have a model backend without a real provider.
 *
 * <p>
 * The framework deliberately ships no default {@code AiCompletionPort} — a real
 * application supplies one by adding a Spring AI model starter and configuring
 * its provider. This example carries no provider, so it registers a stub that
 * echoes a fixed completion, keeping the application context self-contained and
 * the {@code @CallAi} showcases runnable offline. {@link ConditionalOnMissingBean}
 * lets a test substitute its own port.
 * </p>
 *
 * {@snippet :
 *
 * // DeliverySummary's generated output adapter calls this stub instead of a model.
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
public class ExampleAiConfig {

    /** The deterministic completion the stub model returns. */
    public static final String STUB_COMPLETION = "A concise one-sentence deliverySummary.";

    /**
     * Registers a stub {@link AiCompletionPort} returning a fixed completion so
     * the {@code @CallAi} output adapters run with no real model.
     *
     * @return the stub completion port.
     */
    @Bean
    @ConditionalOnMissingBean
    public AiCompletionPort exampleAiCompletionPort() {

        return prompt -> STUB_COMPLETION;
    }
}
