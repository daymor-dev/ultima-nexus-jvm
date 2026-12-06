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

import java.util.List;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import reactor.adapter.JdkFlowAdapter;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiResponse;
import dev.daymor.ultimanexus.jvm.application.contract.ai.GovernedPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveEmbeddingPort;

/**
 * The reactive embedding port behind the quota governor.
 *
 * <p>
 * Every call goes to the one embedding model the policy pins, whatever model the caller names.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveEmbeddingPort port = new GovernedReactiveEmbeddingPort(calls, rawEmbedding);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class GovernedReactiveEmbeddingPort implements ReactiveEmbeddingPort, GovernedPort {

    /** The governor-backed runner. */
    private final GovernedCalls calls;

    /** The client called. */
    private final ReactiveEmbeddingPort embedding;

    /**
     * Creates the governed port.
     *
     * @param governedCalls the governor-backed runner.
     * @param rawEmbedding  the client to call.
     */
    public GovernedReactiveEmbeddingPort(final GovernedCalls governedCalls, final ReactiveEmbeddingPort rawEmbedding) {

        this.calls = governedCalls;
        this.embedding = rawEmbedding;
    }

    @Override
    public Flow.Publisher<AiResponse<List<float[]>>> embedAll(final @Nullable String model, final List<String> texts) {

        return JdkFlowAdapter
            .publisherToFlowPublisher(calls.embedAll(pinned -> ReactiveCalls.first(embedding.embedAll(pinned, texts))));
    }

    @Override
    public <P> P ungoverned(final Class<P> port) {

        if (port == ReactiveEmbeddingPort.class) {

            return port.cast(embedding);
        }
        throw new IllegalArgumentException(port.getName() + " is not a port this bean governs.");
    }
}
