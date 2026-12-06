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

import java.util.List;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiResponse;
import dev.daymor.ultimanexus.jvm.application.contract.ai.EmbeddingPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveEmbeddingPort;

/**
 * Reactive peer of the blocking Spring AI embedding client, as a {@link Flow.Publisher}.
 *
 * <p>
 * The blocking embedding call runs on Reactor's bounded-elastic scheduler, so the caller's event loop is never held.
 * The publisher is cold, and a failure is signalled as the same
 * {@link dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException} the blocking client throws. It is a
 * bean of its own, separate from {@link SpringAiReactiveChatClient}, so an application that provides its own
 * {@link ReactiveEmbeddingPort} keeps the framework's reactive chat ports and the other way round.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<AiResponse<List<float[]>>> vectors = reactiveEmbeddings.embedAll(null, List.of("a", "b"));
 * }
 *
 * @author Malcolm Rozé
 * @see    SpringAiEmbeddingClient
 * @see    SpringAiReactiveChatClient
 * @since  0.9.0
 */
public final class SpringAiReactiveEmbeddingClient implements ReactiveEmbeddingPort {

    /** The blocking embedding port. */
    private final EmbeddingPort embeddingPort;

    /**
     * Creates the reactive client over a blocking embedding port.
     *
     * @param embedding the blocking embedding port.
     */
    public SpringAiReactiveEmbeddingClient(final EmbeddingPort embedding) {

        this.embeddingPort = embedding;
    }

    @Override
    public Flow.Publisher<AiResponse<List<float[]>>> embedAll(final @Nullable String model, final List<String> texts) {

        return JdkFlowAdapter.publisherToFlowPublisher(
            Mono.fromCallable(() -> embeddingPort.embedAll(model, texts)).subscribeOn(Schedulers.boundedElastic()));
    }
}
