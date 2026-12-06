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

import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Runtime configuration for the framework's AI runtime, bound from
 * {@code ultima-nexus.ai.*}.
 *
 * <p>
 * Whether an entity calls a model at all is decided by the {@code @CallAi}
 * annotation on its source record — these properties govern only the backend.
 * {@code rag.enabled} turns retrieval augmentation on for completions that opt
 * in with {@code @CallAi(rag = true)}: when {@code true} and a
 * {@code VectorStore} bean is present, the completion client augments prompts
 * with retrieved context. The provider, model id, and credentials are supplied
 * by the chosen Spring AI model starter's own properties (for example
 * {@code spring.ai.openai.*}), not here, keeping the framework provider-neutral.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties
 * ultima-nexus.ai.rag.enabled=true
 * ultima-nexus.ai.models.summarizer=gemini-3.5-flash-lite
 * }
 *
 * @param  rag    the retrieval-augmentation settings.
 * @param  models aliases a call's model name maps through to the provider model id
 *                ({@code ultima-nexus.ai.models.summarizer=gemini-3.5-flash-lite});
 *                a name without an alias is sent as the provider id itself.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.ai")
public record AiProperties(@DefaultValue Rag rag, Map<String, String> models) {

    /**
     * Defaults the model aliases to none.
     *
     * @param rag    the retrieval-augmentation settings.
     * @param models the model alias to provider model id mapping, or {@code null}.
     */
    public AiProperties {

        if (models == null) {

            models = Map.of();
        }
    }

    /**
     * Retrieval-augmentation settings.
     *
     * @param  enabled whether {@code @CallAi(rag = true)} completions are
     *                 augmented with documents retrieved from the vector
     *                 store; defaults to {@code false}.
     * @author         Malcolm Rozé
     * @since          0.9.0
     */
    public record Rag(@DefaultValue("false") boolean enabled) {

    }
}
