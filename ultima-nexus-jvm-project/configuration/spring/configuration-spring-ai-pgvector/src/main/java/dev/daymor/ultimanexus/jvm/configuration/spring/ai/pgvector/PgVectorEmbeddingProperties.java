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

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Selection of the embedder the pgvector stores embed through, bound to
 * {@code ultima-nexus.ai.pgvector.embedding-bean}.
 *
 * {@snippet lang=properties :
 *
 * ultima-nexus.ai.pgvector.embedding-bean=governedEmbeddingPort
 * }
 *
 * @param  embeddingBean optional name of the {@code EmbeddingPort} or
 *                       {@code ReactiveEmbeddingPort} bean the stores embed
 *                       through; by default the context's port (the governed
 *                       one when the quota capability is on).
 * @author               Malcolm Rozé
 * @see                  PgVectorEmbeddings
 * @since                0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.ai.pgvector")
public record PgVectorEmbeddingProperties(@Nullable String embeddingBean) {}
