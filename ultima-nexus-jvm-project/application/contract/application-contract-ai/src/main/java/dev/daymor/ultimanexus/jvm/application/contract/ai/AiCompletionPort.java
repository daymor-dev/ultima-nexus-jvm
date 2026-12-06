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

package dev.daymor.ultimanexus.jvm.application.contract.ai;

/**
 * Outbound port the generated AI output adapter calls to obtain a free-text
 * completion from a model.
 *
 * <p>
 * The single seam between the framework's AI output adapter and whichever AI
 * client backend is active. The default implementation forwards to Spring
 * AI's {@code ChatClient}; alternative backends implement the same port. The
 * generated adapter depends only on this port, so swapping the backend never
 * touches generated code — exactly as {@code HttpClientPort} decouples the
 * HTTP output adapter from its client.
 * </p>
 *
 * <p>
 * The {@link AiPrompt} names a logical model, not a provider; the active
 * backend resolves the model and its options from configuration. Whether the
 * call is retrieval-augmented is the backend's concern, so no AI-library type
 * leaks into the core.
 * </p>
 *
 * {@snippet :
 * AiCompletionPort aiCompletionPort = ...;
 * AiPrompt prompt = AiPrompt.of("summarizer", "Summarize: " + article.body());
 * String summary = aiCompletionPort.complete(prompt);
 * }
 *
 * @author Malcolm Rozé
 * @see    AiPrompt
 * @see    AiStructuredPort
 * @since  0.9.0
 */
@FunctionalInterface
public interface AiCompletionPort {

    /**
     * Sends a prompt and returns the model's free-text completion.
     *
     * @param  prompt            the prompt to send, never {@code null}.
     * @return                   the completion text, never {@code null}.
     * @throws AiClientException when the call fails with a transport or
     *                           model-side error.
     */
    String complete(AiPrompt prompt);

    /**
     * Sends a prompt and returns the completion with the usage the provider
     * reported.
     *
     * <p>
     * The default delegates to {@link #complete(AiPrompt)} and reports no
     * usage; a backend that can read the provider's token counts overrides it.
     * </p>
     *
     * @param  prompt            the prompt to send, never {@code null}.
     * @return                   the completion and its usage, never
     *                           {@code null}.
     * @throws AiClientException when the call fails.
     */
    default AiResponse<String> completeWithUsage(final AiPrompt prompt) {

        return AiResponse.unmetered(complete(prompt));
    }
}
