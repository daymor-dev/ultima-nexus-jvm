/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.indexer;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.embedding.ReactiveEmbeddingReprocessPort;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.EmbeddingIndexer;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.EngineEmbeddingReprocess;

/**
 * The port application code asks to embed rows again, served by the indexer. Imported by
 * {@link AiEmbeddingIndexerAutoConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
class EmbeddingReprocessConfiguration {

    /**
     * Registers the port.
     *
     * @param  indexer the indexer.
     * @return         the port.
     */
    @Bean
    @ConditionalOnMissingBean
    ReactiveEmbeddingReprocessPort ultimaNexusEmbeddingReprocess(final EmbeddingIndexer indexer) {

        return new EngineEmbeddingReprocess(indexer);
    }
}
