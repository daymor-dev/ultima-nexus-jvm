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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.pgvector;

import java.util.List;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiResponse;
import dev.daymor.ultimanexus.jvm.application.contract.ai.EmbeddingPort;

/**
 * An {@link EmbeddingPort} resolved from the context when first used, so the
 * store can be created before the embedding port is registered.
 *
 * {@snippet :
 *
 * EmbeddingPort port = new LazyEmbeddingPort(() -> beanFactory.getBean(EmbeddingPort.class));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class LazyEmbeddingPort implements EmbeddingPort {

    /** Resolves the embedding port. */
    private final Supplier<EmbeddingPort> provider;

    LazyEmbeddingPort(final Supplier<EmbeddingPort> provider) {

        this.provider = provider;
    }

    @Override
    public float[] embed(final String text) {

        return provider.get().embed(text);
    }

    @Override
    public AiResponse<List<float[]>> embedAll(final @Nullable String model, final List<String> texts) {

        return provider.get().embedAll(model, texts);
    }
}
