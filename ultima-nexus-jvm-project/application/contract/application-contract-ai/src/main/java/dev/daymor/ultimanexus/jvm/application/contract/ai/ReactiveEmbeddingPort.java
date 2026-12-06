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

import java.util.List;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;

/**
 * Reactive outbound port for embeddings, for a WebFlux application that must
 * not block the event loop on a model call.
 *
 * <p>
 * The reactive peer of {@link EmbeddingPort#embedAll(String, List)}: the
 * publisher emits one {@link AiResponse} holding one vector per text and the
 * provider's usage, or signals an {@link AiClientException} that carries the
 * provider's status and retry hint.
 * </p>
 *
 * {@snippet :
 * ReactiveEmbeddingPort port = ...;
 * Flow.Publisher<AiResponse<List<float[]>>> vectors = port.embedAll(null, List.of("first", "second"));
 * }
 *
 * @author Malcolm Rozé
 * @see    EmbeddingPort
 * @since  0.9.0
 */
@FunctionalInterface
public interface ReactiveEmbeddingPort {

    /**
     * Embeds the texts in one request and emits the vectors with the usage.
     *
     * @param  model the embedding model id or alias, or {@code null}/blank for
     *               the backend default.
     * @param  texts the texts to embed, never {@code null}.
     * @return       a publisher emitting one response, never {@code null}.
     */
    Flow.Publisher<AiResponse<List<float[]>>> embedAll(@Nullable String model, List<String> texts);
}
