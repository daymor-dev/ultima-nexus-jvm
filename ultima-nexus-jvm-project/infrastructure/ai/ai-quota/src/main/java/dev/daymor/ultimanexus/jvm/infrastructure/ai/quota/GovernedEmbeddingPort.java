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

import java.time.Duration;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiResponse;
import dev.daymor.ultimanexus.jvm.application.contract.ai.EmbeddingPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.GovernedPort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.CallBlocking;

/**
 * The embedding port behind the quota governor.
 *
 * <p>
 * Every call goes to the one embedding model the policy pins, whatever model
 * the caller names: vectors of different models are never comparable, so a
 * caller cannot move them to another model by accident.
 * </p>
 *
 * <p>
 * The wait is bounded: a call not answered within {@code ultima-nexus.call.timeout}
 * (two minutes by default), or within the timeout given to the constructor, fails
 * with a {@link dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.CallBlockingException}.
 * </p>
 *
 * {@snippet :
 *
 * EmbeddingPort port = new GovernedEmbeddingPort(calls, rawEmbedding);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class GovernedEmbeddingPort implements EmbeddingPort, GovernedPort {

    /** The governor-backed runner. */
    private final GovernedCalls calls;

    /** The client called. */
    private final EmbeddingPort embedding;

    /** The longest a call waits, or {@code null} for the configured default. */
    private final @Nullable Duration timeout;

    /**
     * Creates the governed port.
     *
     * @param governedCalls the governor-backed runner.
     * @param rawEmbedding  the client to call.
     */
    public GovernedEmbeddingPort(final GovernedCalls governedCalls, final EmbeddingPort rawEmbedding) {

        this(governedCalls, rawEmbedding, null);
    }

    /**
     * Creates the governed port with its own call timeout.
     *
     * @param governedCalls the governor-backed runner.
     * @param rawEmbedding  the client to call.
     * @param callTimeout   the longest one call waits, or {@code null} for {@code ultima-nexus.call.timeout}.
     */
    public GovernedEmbeddingPort(
        final GovernedCalls governedCalls, final EmbeddingPort rawEmbedding, final @Nullable Duration callTimeout) {

        this.calls = governedCalls;
        this.embedding = rawEmbedding;
        this.timeout = callTimeout;
    }

    @Override
    public float[] embed(final String text) {

        return embedAll(null, List.of(text)).value().getFirst();
    }

    @Override
    public AiResponse<List<float[]>> embedAll(final @Nullable String model, final List<String> texts) {

        return Objects.requireNonNull(CallBlocking.await("the embedding",
            calls.embedAll(pinned -> embedding.embedAll(pinned, texts)), CallBlocking.orDefault(timeout)));
    }

    @Override
    public <P> P ungoverned(final Class<P> port) {

        if (port == EmbeddingPort.class) {

            return port.cast(embedding);
        }
        throw new IllegalArgumentException(port.getName() + " is not a port this bean governs.");
    }
}
