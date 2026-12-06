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
 * Reactive outbound port the generated reactive AI output adapter calls to
 * obtain a free-text completion non-blockingly.
 *
 * <p>
 * The reactive peer of {@link AiCompletionPort}: instead of returning the
 * completion directly it returns a {@link Flow.Publisher} that emits the
 * single completion once the model responds, so a reactive output adapter
 * never blocks the event loop waiting on the model. The default implementation
 * forwards to Spring AI's reactive {@code ChatClient.stream}; the generated
 * adapter depends only on this vendor-neutral port, so swapping the backend
 * never touches generated code.
 * </p>
 *
 * {@snippet :
 * ReactiveAiCompletionPort aiCompletionPort = ...;
 * AiPrompt prompt = AiPrompt.of("summarizer", "Summarize: " + article.body());
 * Flow.Publisher<String> summary = aiCompletionPort.complete(prompt);
 * }
 *
 * @author Malcolm Rozé
 * @see    AiCompletionPort
 * @see    AiPrompt
 * @since  0.9.0
 */
@FunctionalInterface
public interface ReactiveAiCompletionPort {

    /**
     * Sends a prompt and emits the model's free-text completion reactively.
     *
     * @param  prompt the prompt to send, never {@code null}.
     * @return        a publisher emitting the single completion on
     *                completion, never {@code null}.
     */
    Flow.Publisher<String> complete(AiPrompt prompt);

    /**
     * Sends a prompt and emits the completion with the usage the provider reported.
     *
     * <p>
     * The default delegates to {@link #complete(AiPrompt)} and reports no usage; a backend that can read the
     * provider's token counts overrides it. The quota governor calls this one, so the tokens of a free-text call are
     * settled with what the provider counted.
     * </p>
     *
     * @param  prompt the prompt to send, never {@code null}.
     * @return        a publisher emitting the single completion and its usage, never {@code null}.
     */
    default Flow.Publisher<AiResponse<String>> completeWithUsage(final AiPrompt prompt) {

        final Flow.Publisher<String> text = complete(prompt);

        return subscriber -> text.subscribe(new UnmeteredSubscriber(subscriber));
    }
}
