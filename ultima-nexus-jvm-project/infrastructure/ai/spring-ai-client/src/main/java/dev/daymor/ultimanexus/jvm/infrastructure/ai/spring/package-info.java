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

/**
 * Spring AI backend for the vendor-neutral AI contracts.
 *
 * <p>
 * Implements the framework's AI ports over Spring AI: the
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.ai.spring.SpringAiCompletionClient}
 * fulfils
 * {@link dev.daymor.ultimanexus.jvm.application.contract.ai.AiCompletionPort}
 * and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.ai.AiStructuredPort}
 * through a {@code ChatClient}, the
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.ai.spring.SpringAiEmbeddingClient}
 * fulfils
 * {@link dev.daymor.ultimanexus.jvm.application.contract.ai.EmbeddingPort}
 * through an {@code EmbeddingModel}, and the
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.ai.spring.SpringAiVectorStoreClient}
 * fulfils
 * {@link dev.daymor.ultimanexus.jvm.application.contract.ai.VectorStorePort}
 * through a {@code VectorStore}. Each backend translates its Spring AI
 * exceptions into the neutral
 * {@link dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException},
 * so neither the generated adapter nor the application depends on a Spring AI
 * type.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.ai.spring;

import org.jspecify.annotations.NullMarked;
