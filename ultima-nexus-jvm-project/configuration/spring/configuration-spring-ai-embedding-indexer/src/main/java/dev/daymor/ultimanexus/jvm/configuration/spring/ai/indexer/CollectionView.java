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

import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingDefinition;

/**
 * What the operator route shows of a collection: its identity and limits.
 *
 * {@snippet :
 *
 * CollectionView view = CollectionView.of(definition, true);
 * }
 *
 * @param  name             the collection name.
 * @param  textVersion      the text version.
 * @param  batchSize        the texts per embedding request.
 * @param  maxBatchesPerRun the batches per sweep.
 * @param  maxTextChars     the characters of a text that are embedded.
 * @param  enabled          {@code false} while the source is switched off and its sweeps answer {@code PAUSED}.
 * @author                  Malcolm Rozé
 * @since                   0.9.0
 */
public record CollectionView(
    String name, int textVersion, int batchSize, int maxBatchesPerRun, int maxTextChars, boolean enabled) {

    /**
     * Creates the view of a definition.
     *
     * {@snippet :
     *
     * CollectionView view = CollectionView.of(definition, true);
     * }
     *
     * @param  definition the definition.
     * @param  enabled    whether the source is switched on.
     * @return            the view.
     */
    public static CollectionView of(final EmbeddingDefinition definition, final boolean enabled) {

        return new CollectionView(definition.name(), definition.textVersion(), definition.batchSize(),
            definition.maxBatchesPerRun(), definition.maxTextChars(), enabled);
    }
}
