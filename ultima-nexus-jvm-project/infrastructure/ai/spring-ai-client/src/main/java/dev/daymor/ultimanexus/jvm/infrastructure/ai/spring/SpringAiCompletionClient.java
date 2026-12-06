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

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ResponseEntity;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.vectorstore.VectorStore;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiCompletionPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiPrompt;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiResponse;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiStructuredPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiUsage;

/**
 * {@link AiCompletionPort} and {@link AiStructuredPort} backed by Spring AI's
 * {@link ChatClient}.
 *
 * <p>
 * The default AI backend. A free-text completion is the chat client's
 * {@code .call().content()}; a structured completion is
 * {@code .call().entity(type)}, which drives the model's native
 * structured-output mode and binds the response to the requested type. When a
 * {@link VectorStore} is supplied the completion is retrieval-augmented with a
 * {@link QuestionAnswerAdvisor}, so the same backend serves plain and
 * RAG calls. Any Spring AI failure is translated into the neutral
 * {@link AiClientException}, so no Spring AI type leaks through the port.
 * </p>
 *
 * {@snippet :
 *
 * AiCompletionPort port = new SpringAiCompletionClient(ChatClient.builder(chatModel), null);
 *
 * String summary = port.complete(AiPrompt.of("summarizer", "Summarize: " + body));
 * }
 *
 * @author Malcolm Rozé
 * @see    AiCompletionPort
 * @see    AiStructuredPort
 * @since  0.9.0
 */
public final class SpringAiCompletionClient implements AiCompletionPort, AiStructuredPort {

    /** Message prefix for a completion failure. */
    private static final String COMPLETION_FAILED = "AI completion for model '";

    /** Message prefix for a structured completion failure. */
    private static final String STRUCTURED_FAILED = "AI structured completion for model '";

    /** Message suffix closing a model-scoped failure. */
    private static final String FAILED_SUFFIX = "' failed";

    /** The chat client the calls are issued through. */
    private final ChatClient chatClient;

    /** Resolves the per-call model name. */
    private final ModelAliases modelAliases;

    /** The vector store enabling RAG, or {@code null} when retrieval is off. */
    @Nullable
    private final VectorStore vectorStore;

    /**
     * Creates a backend over the given chat client builder, optionally
     * enabling retrieval augmentation.
     *
     * @param chatClientBuilder the chat client builder, never {@code null}.
     * @param ragVectorStore    the vector store enabling RAG, or {@code null}
     *                          to disable retrieval augmentation.
     * @param aliases           the aliases resolving a call's model name.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "The vector store is a Spring-managed shared singleton, not owned mutable state.")
    public SpringAiCompletionClient(
        final ChatClient.Builder chatClientBuilder, final @Nullable VectorStore ragVectorStore,
        final ModelAliases aliases) {

        this.chatClient = chatClientBuilder.build();
        this.vectorStore = ragVectorStore;
        this.modelAliases = aliases;
    }

    @Override
    public String complete(final AiPrompt prompt) {

        return completeWithUsage(prompt).value();
    }

    @Override
    public <T> T complete(final AiPrompt prompt, final Class<T> type) {

        return completeWithUsage(prompt, type).value();
    }

    @Override
    @SuppressWarnings({
        "checkstyle:IllegalCatch", "PMD.AvoidCatchingGenericException"
    })
    public AiResponse<String> completeWithUsage(final AiPrompt prompt) {

        try {

            final @Nullable ChatResponse response = request(prompt).call().chatResponse();

            return new AiResponse<>(textOf(response), usageOf(response), modelOf(response, prompt));
        } catch (final RuntimeException exception) {

            throw ProviderFailure.translate(COMPLETION_FAILED + prompt.model() + FAILED_SUFFIX, exception);
        }
    }

    @Override
    @SuppressWarnings({
        "checkstyle:IllegalCatch", "PMD.AvoidCatchingGenericException"
    })
    public <T> AiResponse<T> completeWithUsage(final AiPrompt prompt, final Class<T> type) {

        final ResponseEntity<ChatResponse, T> entity;

        try {

            entity = request(prompt).call().responseEntity(type);
        } catch (final RuntimeException exception) {

            throw ProviderFailure.translate(STRUCTURED_FAILED + prompt.model() + FAILED_SUFFIX, exception);
        }

        final @Nullable T value = entity.entity();

        if (value == null) {

            throw new AiClientException(
                STRUCTURED_FAILED + prompt.model() + FAILED_SUFFIX + ": the model returned no " + type.getSimpleName());
        }

        return new AiResponse<>(value, usageOf(entity.response()), modelOf(entity.response(), prompt));
    }

    private ChatClient.ChatClientRequestSpec request(final AiPrompt prompt) {

        ChatClient.ChatClientRequestSpec spec = chatClient.prompt().user(prompt.user());
        final @Nullable String model = modelAliases.resolve(prompt.model());

        if (model != null) {

            spec = spec.options(ChatOptions.builder().model(model));
        }

        final @Nullable String system = prompt.system();

        if (system != null && !system.isEmpty()) {

            spec = spec.system(system);
        }

        if (vectorStore != null) {

            spec = spec.advisors(QuestionAnswerAdvisor.builder(vectorStore).build());
        }

        return spec;
    }

    private static String textOf(final @Nullable ChatResponse response) {

        if (response == null || response.getResult() == null) {

            return "";
        }

        final AssistantMessage output = response.getResult().getOutput();
        final @Nullable String text = output.getText();

        if (text == null) {

            return "";
        }

        return text;
    }

    private static AiUsage usageOf(final @Nullable ChatResponse response) {

        if (response == null || response.getMetadata() == null) {

            return AiUsage.NONE;
        }

        return SpringAiUsage.of(response.getMetadata().getUsage());
    }

    private String modelOf(final @Nullable ChatResponse response, final AiPrompt prompt) {

        if (response != null && response.getMetadata() != null && !response.getMetadata().getModel().isEmpty()) {

            return response.getMetadata().getModel();
        }

        final @Nullable String resolved = modelAliases.resolve(prompt.model());

        if (resolved == null) {

            return "";
        }

        return resolved;
    }
}
