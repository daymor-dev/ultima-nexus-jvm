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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.quota;

import java.util.concurrent.Flow;

import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiPrompt;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiResponse;
import dev.daymor.ultimanexus.jvm.application.contract.ai.GovernedPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveAiCompletionPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveAiStructuredPort;

/**
 * The reactive chat ports behind the quota governor.
 *
 * <p>
 * The wrapped reactive clients run on the governor's bounded-elastic scheduler, so a slot wait never holds an event
 * loop. A refused call signals {@code QuotaExhausted} or {@code AiUnavailable} on the returned publisher.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveAiCompletionPort port = new GovernedReactiveChatPort(calls, rawCompletion, rawStructured);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class GovernedReactiveChatPort
    implements ReactiveAiCompletionPort, ReactiveAiStructuredPort, GovernedPort {

    /** The governor-backed runner. */
    private final GovernedCalls calls;

    /** The client called for free text. */
    private final ReactiveAiCompletionPort completion;

    /** The client called for typed answers. */
    private final ReactiveAiStructuredPort structured;

    /**
     * Creates the governed ports.
     *
     * @param governedCalls the governor-backed runner.
     * @param rawCompletion the client to call for free text.
     * @param rawStructured the client to call for typed answers.
     */
    public GovernedReactiveChatPort(
        final GovernedCalls governedCalls, final ReactiveAiCompletionPort rawCompletion,
        final ReactiveAiStructuredPort rawStructured) {

        this.calls = governedCalls;
        this.completion = rawCompletion;
        this.structured = rawStructured;
    }

    @Override
    public Flow.Publisher<String> complete(final AiPrompt prompt) {

        return JdkFlowAdapter.publisherToFlowPublisher(text(prompt).map(AiResponse::value));
    }

    @Override
    public <T> Flow.Publisher<AiResponse<T>> complete(final AiPrompt prompt, final Class<T> type) {

        return JdkFlowAdapter.publisherToFlowPublisher(calls.chat(prompt, AiNeed.STRUCTURED, type,
            chosen -> ReactiveCalls.first(structured.complete(chosen, type))));
    }

    @Override
    public Flow.Publisher<AiResponse<String>> completeWithUsage(final AiPrompt prompt) {

        return JdkFlowAdapter.publisherToFlowPublisher(text(prompt));
    }

    private Mono<AiResponse<String>> text(final AiPrompt prompt) {

        return calls.chat(prompt, AiNeed.TEXT, String.class,
            chosen -> ReactiveCalls.first(completion.completeWithUsage(chosen)));
    }

    @Override
    public <P> P ungoverned(final Class<P> port) {

        if (port == ReactiveAiCompletionPort.class) {

            return port.cast(completion);
        }

        if (port == ReactiveAiStructuredPort.class) {

            return port.cast(structured);
        }
        throw new IllegalArgumentException(port.getName() + " is not a port this bean governs.");
    }
}
