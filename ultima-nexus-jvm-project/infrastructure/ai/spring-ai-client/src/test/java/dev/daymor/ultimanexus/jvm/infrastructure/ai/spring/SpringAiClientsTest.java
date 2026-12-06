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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.spring;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Flow;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.ai.embedding.EmbeddingResponseMetadata;
import reactor.adapter.JdkFlowAdapter;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiPrompt;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiResponse;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiUsage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the Spring AI completion, embedding and reactive clients
 * against fake chat and embedding models.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SpringAiClientsTest {

    /** A test literal. */
    private static final String SERVED_BY = "served-by";

    /** A test literal. */
    private static final String EMBEDDED_BY = "embedded-by";

    /** A test literal. */
    private static final String HELLO = "hello";

    /** A test literal. */
    private static final String GEMMA = "gemma-4-31b-it";

    /** A test literal. */
    private static final String VERDICT_JSON = "{\"label\":\"ok\"}";

    /** A test literal. */
    private static final String JUDGE = "judge";

    /** A test literal. */
    private static final String EMBED_MODEL = "gemini-embedding-2";

    /** Prompt tokens the fake chat model reports. */
    private static final int PROMPT_TOKENS = 11;

    /** Completion tokens the fake chat model reports. */
    private static final int COMPLETION_TOKENS = 7;

    /** Total tokens the fake chat model reports. */
    private static final int TOTAL_TOKENS = 18;

    /** Tokens the fake embedding model reports. */
    private static final int EMBED_TOKENS = 5;

    /** The retry hint in the quota message, in seconds. */
    private static final int RETRY_SECONDS = 12;

    /** The batch size sent in one request. */
    private static final int BATCH = 3;

    /** The alias used on calls. */
    private static final String ALIAS = "summarizer";

    /** The provider id the alias maps to. */
    private static final String PROVIDER_ID = "gemini-3.5-flash-lite";

    /** The aliases of the clients under test. */
    private static final ModelAliases ALIASES = new ModelAliases(Map.of(ALIAS, PROVIDER_ID));

    private static SpringAiCompletionClient completionClient(final ChatModel model) {

        return new SpringAiCompletionClient(ChatClient.builder(model), null, ALIASES);
    }

    @Test
    void shouldSendPerCallModelResolvedThroughAlias() {

        final FakeChatModel chat = new FakeChatModel(HELLO, null);

        completionClient(chat).complete(AiPrompt.of(ALIAS, "hi"));
        completionClient(chat).complete(AiPrompt.of(GEMMA, "hi"));

        assertThat(chat.models).containsExactly(PROVIDER_ID, GEMMA);
    }

    @Test
    void shouldReturnCompletionWithProviderUsage() {

        final AiResponse<String> response
            = completionClient(new FakeChatModel(HELLO, null)).completeWithUsage(AiPrompt.of(ALIAS, "hi"));

        assertThat(response.value()).isEqualTo(HELLO);
        assertThat(response.usage()).isEqualTo(new AiUsage(PROMPT_TOKENS, COMPLETION_TOKENS, TOTAL_TOKENS));
        assertThat(response.model()).isEqualTo(SERVED_BY);
    }

    @Test
    void shouldReturnStructuredCompletionWithUsage() {

        final AiResponse<Verdict> response = completionClient(new FakeChatModel(VERDICT_JSON, null))
            .completeWithUsage(AiPrompt.of(ALIAS, JUDGE), Verdict.class);

        assertThat(response.value()).isEqualTo(new Verdict("ok"));
        assertThat(response.usage().totalTokens()).isEqualTo(TOTAL_TOKENS);
    }

    @Test
    void shouldCarryStatusAndRetryHintOnFailure() {

        final IllegalStateException quota
            = new IllegalStateException("429 RESOURCE_EXHAUSTED. Please retry in " + RETRY_SECONDS + "s.");
        final SpringAiCompletionClient client = completionClient(new FakeChatModel(null, quota));

        assertThatThrownBy(() -> client.completeWithUsage(AiPrompt.of(ALIAS, "hi")))
            .isInstanceOfSatisfying(AiClientException.class, failure -> {

                assertThat(failure.isRateLimited()).isTrue();
                assertThat(failure.retryAfter())
                    .hasValueSatisfying(wait -> assertThat(wait.toSeconds()).isEqualTo(RETRY_SECONDS));
                assertThat(failure.getCause()).isSameAs(quota);
            });
    }

    @Test
    void shouldEmbedBatchInOneRequestWithModelAndUsage() {

        final FakeEmbeddingModel embedding = new FakeEmbeddingModel();
        final SpringAiEmbeddingClient client = new SpringAiEmbeddingClient(embedding, ALIASES);

        final AiResponse<List<float[]>> response = client.embedAll(EMBED_MODEL, List.of("a", "b", "c"));

        assertThat(embedding.batches).containsExactly(BATCH);
        assertThat(embedding.models).containsExactly(EMBED_MODEL);
        assertThat(response.value()).hasSize(BATCH);
        assertThat(response.value().get(2)).containsExactly(2f);
        assertThat(response.usage().totalTokens()).isEqualTo(EMBED_TOKENS);
        assertThat(response.model()).isEqualTo(EMBEDDED_BY);
    }

    @Test
    void shouldEmitStructuredAnswerOnReactivePort() {

        final SpringAiCompletionClient blocking = completionClient(new FakeChatModel(VERDICT_JSON, null));
        final SpringAiReactiveChatClient reactive = new SpringAiReactiveChatClient(blocking, blocking);

        final Flow.Publisher<AiResponse<Verdict>> publisher
            = reactive.complete(AiPrompt.of(ALIAS, JUDGE), Verdict.class);

        assertThat(JdkFlowAdapter.flowPublisherToFlux(publisher).blockFirst().value()).isEqualTo(new Verdict("ok"));
    }

    @Test
    void shouldEmitCompletionWithProviderUsageOnReactivePort() {

        final SpringAiCompletionClient blocking = completionClient(new FakeChatModel(HELLO, null));
        final SpringAiReactiveChatClient reactive = new SpringAiReactiveChatClient(blocking, blocking);

        final AiResponse<String> response
            = JdkFlowAdapter.flowPublisherToFlux(reactive.completeWithUsage(AiPrompt.of(ALIAS, "hi"))).blockFirst();

        assertThat(response.value()).isEqualTo(HELLO);
        assertThat(response.usage()).isEqualTo(new AiUsage(PROMPT_TOKENS, COMPLETION_TOKENS, TOTAL_TOKENS));
    }

    @Test
    void shouldEmitEmbeddingsOnReactivePort() {

        final SpringAiReactiveEmbeddingClient reactive
            = new SpringAiReactiveEmbeddingClient(new SpringAiEmbeddingClient(new FakeEmbeddingModel(), ALIASES));

        final AiResponse<List<float[]>> response
            = JdkFlowAdapter.flowPublisherToFlux(reactive.embedAll(null, List.of("a", "b"))).blockFirst();

        assertThat(response.value()).hasSize(2);
    }

    /** A chat model recording the model of every prompt and answering with usage. */
    private static final class FakeChatModel implements ChatModel {

        /** The model of every prompt received. */
        private final List<String> models = new ArrayList<>();

        /** The answer returned. */
        private final String answer;

        /** The failure to throw, or {@code null}. */
        private final IllegalStateException failure;

        FakeChatModel(final String answer, final IllegalStateException failure) {

            this.answer = answer;
            this.failure = failure;
        }

        @Override
        public ChatResponse call(final Prompt prompt) {

            if (failure != null) {

                throw failure;
            }

            models.add(prompt.getOptions().getModel());

            return ChatResponse.builder()
                .generations(List.of(new Generation(new AssistantMessage(answer))))
                .metadata(ChatResponseMetadata.builder()
                    .model(SERVED_BY)
                    .usage(new DefaultUsage(PROMPT_TOKENS, COMPLETION_TOKENS, TOTAL_TOKENS))
                    .build())
                .build();
        }
    }

    /** An embedding model recording the model and batch size of every request. */
    private static final class FakeEmbeddingModel implements EmbeddingModel {

        /** The model of every request received. */
        private final List<String> models = new ArrayList<>();

        /** The size of every request received. */
        private final List<Integer> batches = new ArrayList<>();

        @Override
        public EmbeddingResponse call(final EmbeddingRequest request) {

            models.add(request.getOptions().getModel());
            batches.add(request.getInstructions().size());

            final List<Embedding> results = new ArrayList<>();

            for (int index = 0; index < request.getInstructions().size(); index++) {

                results.add(new Embedding(new float[] {
                    index
                }, index));
            }

            return new EmbeddingResponse(results,
                new EmbeddingResponseMetadata(EMBEDDED_BY, new DefaultUsage(EMBED_TOKENS, 0, EMBED_TOKENS)));
        }

        @Override
        public float[] embed(final org.springframework.ai.document.Document document) {

            return new float[0];
        }
    }

    /**
     * A structured answer.
     *
     * @param label the verdict.
     */
    record Verdict(String label) {

    }
}
