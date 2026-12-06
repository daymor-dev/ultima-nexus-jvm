/*
 * Copyright (C) 2026 daymor.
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

package zz.fake;

import java.util.List;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Stands in for a Spring AI model provider auto-configuration. Its package sorts alphabetically after the framework's
 * own, as {@code org.springframework.ai.*} does, so it is processed after {@code AiAutoConfig} unless that declares an
 * ordering.
 */
@AutoConfiguration
public final class FakeModelAutoConfig {

    @Bean
    ChatClient.Builder chatClientBuilder() {

        return ChatClient.builder(prompt -> new ChatResponse(List.of()));
    }

    @Bean
    EmbeddingModel embeddingModel() {

        return new EmbeddingModel() {

            @Override
            public EmbeddingResponse call(final EmbeddingRequest request) {

                return new EmbeddingResponse(List.of());
            }

            @Override
            public float[] embed(final org.springframework.ai.document.Document document) {

                return new float[0];
            }
        };
    }
}
