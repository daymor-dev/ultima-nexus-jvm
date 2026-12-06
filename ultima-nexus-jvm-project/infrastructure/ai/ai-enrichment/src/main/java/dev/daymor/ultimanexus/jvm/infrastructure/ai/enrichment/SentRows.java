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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentSource;
import dev.daymor.ultimanexus.jvm.application.contract.job.NonRetryableJobException;

/**
 * Turns rows into what is sent: the declared fields and the identifier, and nothing else. A source that offers a key
 * it did not declare fails the batch before anything leaves the system, for batch rows and reference rows alike.
 */
final class SentRows {

    /** The reserved key of the row identifier in the data block. */
    private static final String ID = "id";

    private SentRows() {

        // Not instantiable
    }

    static <I> List<Map<String, String>> of(final EnrichmentSource<I, ?, ?, ?> source, final List<I> rows) {

        final List<Map<String, String>> sent = new ArrayList<>();

        for (final I row: rows) {

            final Map<String, String> fields = source.fields(row);

            if (!PromptBuilder.allowed(fields.keySet(), source.definition())) {

                throw new NonRetryableJobException("An enrichment source offered a field it did not declare.");
            }

            sent.add(withId(fields, source.idOf(row)));
        }
        return sent;
    }

    private static Map<String, String> withId(final Map<String, String> fields, final String id) {

        final Map<String, String> entry = new LinkedHashMap<>(fields);

        entry.put(ID, id);
        return entry;
    }
}
