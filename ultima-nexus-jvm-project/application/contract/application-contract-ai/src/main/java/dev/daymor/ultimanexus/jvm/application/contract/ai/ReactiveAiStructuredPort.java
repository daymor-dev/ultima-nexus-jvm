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

import java.util.concurrent.Flow;

/**
 * Reactive outbound port for a typed, structured completion, for a WebFlux
 * application that must not block the event loop on a model call.
 *
 * <p>
 * The reactive peer of {@link AiStructuredPort}: the publisher emits one
 * {@link AiResponse} (the parsed value and the provider's usage) and
 * completes, or signals an {@link AiClientException} that carries the
 * provider's status and retry hint. The backend owns the thread the blocking
 * client runs on, so the caller never wraps the call in a scheduler.
 * </p>
 *
 * {@snippet :
 * ReactiveAiStructuredPort port = ...;
 * Flow.Publisher<AiResponse<Sentiment>> answer =
 *     port.complete(AiPrompt.of("gemini-flash", review.text()), Sentiment.class);
 * }
 *
 * @author Malcolm Rozé
 * @see    AiStructuredPort
 * @since  0.9.0
 */
@FunctionalInterface
public interface ReactiveAiStructuredPort {

    /**
     * Sends a prompt and emits the parsed completion with its usage.
     *
     * @param  prompt the prompt to send, never {@code null}.
     * @param  type   the type to parse the response into.
     * @param  <T>    the response type.
     * @return        a publisher emitting one response, never {@code null}.
     */
    <T> Flow.Publisher<AiResponse<T>> complete(AiPrompt prompt, Class<T> type);
}
