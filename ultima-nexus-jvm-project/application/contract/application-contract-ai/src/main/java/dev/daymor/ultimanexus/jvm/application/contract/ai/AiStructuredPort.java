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
 * Outbound port the generated AI output adapter calls to obtain a typed,
 * structured completion from a model.
 *
 * <p>
 * The structured peer of {@link AiCompletionPort}: instead of free text it
 * returns an instance of a requested type, parsed from the model's structured
 * output. The default implementation forwards to Spring AI's {@code
 * ChatClient.entity(Class)}, which drives the model's native structured-output
 * mode and binds the response to the type. The generated adapter depends only
 * on this vendor-neutral port, so the backend is swappable without
 * regenerating.
 * </p>
 *
 * {@snippet :
 * record Sentiment(String label, double score) {}
 * AiStructuredPort aiStructuredPort = ...;
 * AiPrompt prompt = AiPrompt.of("classifier", "Classify the sentiment: " + review.text());
 * Sentiment sentiment = aiStructuredPort.complete(prompt, Sentiment.class);
 * }
 *
 * @author Malcolm Rozé
 * @see    AiCompletionPort
 * @see    AiPrompt
 * @since  0.9.0
 */
@FunctionalInterface
public interface AiStructuredPort {

    /**
     * Sends a prompt and returns the model's completion parsed into the
     * requested type.
     *
     * @param  prompt            the prompt to send, never {@code null}.
     * @param  type              the type to parse the structured response
     *                           into, never {@code null}.
     * @param  <T>               the response type.
     * @return                   the parsed response, never {@code null}.
     * @throws AiClientException when the call fails with a transport,
     *                           model-side, or parse error.
     */
    <T> T complete(AiPrompt prompt, Class<T> type);

    /**
     * Sends a prompt and returns the parsed completion with the usage the
     * provider reported.
     *
     * <p>
     * The default delegates to {@link #complete(AiPrompt, Class)} and reports
     * no usage; a backend that can read the provider's token counts overrides
     * it.
     * </p>
     *
     * @param  prompt            the prompt to send, never {@code null}.
     * @param  type              the type to parse the response into.
     * @param  <T>               the response type.
     * @return                   the parsed response and its usage, never
     *                           {@code null}.
     * @throws AiClientException when the call fails with a transport,
     *                           model-side, or parse error.
     */
    default <T> AiResponse<T> completeWithUsage(final AiPrompt prompt, final Class<T> type) {

        return AiResponse.unmetered(complete(prompt, type));
    }
}
