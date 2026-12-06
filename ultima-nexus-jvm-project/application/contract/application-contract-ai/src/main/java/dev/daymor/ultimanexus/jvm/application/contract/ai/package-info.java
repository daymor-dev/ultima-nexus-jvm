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
 * Vendor-neutral outbound AI contracts.
 *
 * <p>
 * Defines the framework-agnostic AI surface the infrastructure layer
 * implements and the generated AI output adapter calls:
 * {@link dev.daymor.ultimanexus.jvm.application.contract.ai.AiCompletionPort}
 * (free-text completion),
 * {@link dev.daymor.ultimanexus.jvm.application.contract.ai.AiStructuredPort}
 * (typed / structured completion),
 * {@link dev.daymor.ultimanexus.jvm.application.contract.ai.EmbeddingPort}
 * (text-to-vector embedding), and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.ai.VectorStorePort}
 * (vector add / similarity search for retrieval-augmented generation),
 * together with the neutral
 * {@link dev.daymor.ultimanexus.jvm.application.contract.ai.AiPrompt},
 * {@link dev.daymor.ultimanexus.jvm.application.contract.ai.VectorDocument},
 * {@link dev.daymor.ultimanexus.jvm.application.contract.ai.VectorQuery}
 * carriers and the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException}
 * failure. No type here depends on Spring AI or any concrete model, so an
 * AI call can be fulfilled by a {@code ChatClient} backend today and a
 * different client later with no change to the core or the generated
 * adapter.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.ai;

import org.jspecify.annotations.NullMarked;
