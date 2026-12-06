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

import java.util.concurrent.Flow;

import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiCompletionPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiPrompt;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiResponse;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiStructuredPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveAiCompletionPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveAiStructuredPort;

/**
 * Reactive peer of the blocking Spring AI chat client: free-text and structured completion as
 * {@link Flow.Publisher}s.
 *
 * <p>
 * Spring AI's {@code call()} blocks, so each call runs on Reactor's bounded-elastic scheduler and the caller's event
 * loop is never held. The publisher is cold: nothing is sent to the provider before it is subscribed, and a failure is
 * signalled as the same {@link dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException} the blocking
 * client throws, carrying the status and retry hint. The two chat ports stay one bean because the quota governor
 * wraps them as a pair; embeddings are a separate bean ({@link SpringAiReactiveEmbeddingClient}), so an application
 * can replace either without switching off the other.
 * </p>
 *
 * <p>
 * The blocking ports it runs must be the ungoverned ones: when the quota governor is active it governs this client
 * itself, so a client built over an already governed port would pass each call through the governor twice. The
 * auto-configuration unwraps the blocking beans with
 * {@link dev.daymor.ultimanexus.jvm.application.contract.ai.GovernedPort}; an application that builds this client by
 * hand does the same.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<AiResponse<Sentiment>> answer
 *     = reactiveClient.complete(AiPrompt.of("gemini-3.5-flash-lite", review.text()), Sentiment.class);
 * }
 *
 * @author Malcolm Rozé
 * @see    SpringAiCompletionClient
 * @see    SpringAiReactiveEmbeddingClient
 * @since  0.9.0
 */
public final class SpringAiReactiveChatClient implements ReactiveAiCompletionPort, ReactiveAiStructuredPort {

    /** The blocking completion port. */
    private final AiCompletionPort completionPort;

    /** The blocking structured port. */
    private final AiStructuredPort structuredPort;

    /**
     * Creates the reactive client over blocking ports.
     *
     * @param completion the blocking completion port.
     * @param structured the blocking structured port.
     */
    public SpringAiReactiveChatClient(final AiCompletionPort completion, final AiStructuredPort structured) {

        this.completionPort = completion;
        this.structuredPort = structured;
    }

    @Override
    public Flow.Publisher<String> complete(final AiPrompt prompt) {

        return publish(Mono.fromCallable(() -> completionPort.complete(prompt)));
    }

    @Override
    public <T> Flow.Publisher<AiResponse<T>> complete(final AiPrompt prompt, final Class<T> type) {

        return publish(Mono.fromCallable(() -> structuredPort.completeWithUsage(prompt, type)));
    }

    @Override
    public Flow.Publisher<AiResponse<String>> completeWithUsage(final AiPrompt prompt) {

        return publish(Mono.fromCallable(() -> completionPort.completeWithUsage(prompt)));
    }

    private static <T> Flow.Publisher<T> publish(final Mono<T> blocking) {

        return JdkFlowAdapter.publisherToFlowPublisher(blocking.subscribeOn(Schedulers.boundedElastic()));
    }
}
