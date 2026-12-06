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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.enrichment;

import java.util.List;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentDefinition;

/**
 * What the operator route shows of a source: its identity, limits and the fields the model may see.
 *
 * {@snippet :
 *
 * SourceView view = SourceView.of(definition);
 * }
 *
 * @param  name             the source name.
 * @param  promptVersion    the prompt version.
 * @param  batchSize        the rows per prompt.
 * @param  maxBatchesPerRun the batches per sweep.
 * @param  fields           the fields the model may see.
 * @author                  Malcolm Rozé
 * @since                   0.9.0
 */
public record SourceView(String name, int promptVersion, int batchSize, int maxBatchesPerRun, List<String> fields) {

    /**
     * Copies the field list.
     *
     * @param name             the source name.
     * @param promptVersion    the prompt version.
     * @param batchSize        the rows per prompt.
     * @param maxBatchesPerRun the batches per sweep.
     * @param fields           the fields.
     */
    public SourceView {

        fields = List.copyOf(fields);
    }

    /**
     * Creates the view of a definition.
     *
     * {@snippet :
     *
     * SourceView view = SourceView.of(definition);
     * }
     *
     * @param  definition the definition.
     * @return            the view.
     */
    public static SourceView of(final EnrichmentDefinition definition) {

        return new SourceView(definition.name(), definition.promptVersion(), definition.batchSize(),
            definition.maxBatchesPerRun(), definition.fields());
    }
}
