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

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.ai.embedding.EmbeddingResponseMetadata;

/** A Spring AI provider that answers every request and counts the requests that reach it. */
final class CountingProvider {

    /** The answer to every chat request. */
    static final String ANSWER = "{\"label\":\"ok\"}";

    /** The tokens reported for every chat request. */
    static final long CHAT_TOKENS = 15L;

    /** The prompt tokens reported. */
    private static final int PROMPT_TOKENS = 10;

    /** The completion tokens reported. */
    private static final int COMPLETION_TOKENS = 5;

    /** The embedding tokens reported. */
    private static final int EMBEDDING_TOKENS = 3;

    /** The chat requests that reached the provider. */
    final AtomicInteger chatRequests = new AtomicInteger();

    /** The embedding requests that reached the provider. */
    final AtomicInteger embeddingRequests = new AtomicInteger();

    /**
     * Returns the chat model.
     *
     * @return the model.
     */
    ChatModel chatModel() {

        return prompt -> {

            chatRequests.incrementAndGet();

            return ChatResponse.builder()
                .generations(List.of(new Generation(new AssistantMessage(ANSWER))))
                .metadata(ChatResponseMetadata.builder()
                    .model("only")
                    .usage(new DefaultUsage(PROMPT_TOKENS, COMPLETION_TOKENS, (int) CHAT_TOKENS))
                    .build())
                .build();
        };
    }

    /**
     * Returns the embedding model.
     *
     * @return the model.
     */
    EmbeddingModel embeddingModel() {

        return new EmbeddingModel() {

            @Override
            public EmbeddingResponse call(final EmbeddingRequest request) {

                embeddingRequests.incrementAndGet();

                final List<Embedding> results = new ArrayList<>();

                for (int index = 0; index < request.getInstructions().size(); index++) {

                    results.add(new Embedding(new float[] {
                        1F
                    }, index));
                }
                return new EmbeddingResponse(results,
                    new EmbeddingResponseMetadata("emb", new DefaultUsage(EMBEDDING_TOKENS, 0, EMBEDDING_TOKENS)));
            }

            @Override
            public float[] embed(final Document document) {

                return new float[] {
                    1F
                };
            }
        };
    }
}
