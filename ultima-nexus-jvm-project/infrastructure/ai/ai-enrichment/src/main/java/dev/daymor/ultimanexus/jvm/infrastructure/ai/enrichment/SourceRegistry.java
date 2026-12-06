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

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentSource;
import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.NonRetryableJobException;

/**
 * The declared sources by name, in declaration order, checked once: names unique, at least one field each.
 */
final class SourceRegistry {

    /** The sources by name. */
    private final Map<String, EnrichmentSource<?, ?, ?, ?>> sources;

    SourceRegistry(final Collection<? extends EnrichmentSource<?, ?, ?, ?>> declared) {

        final Map<String, EnrichmentSource<?, ?, ?, ?>> byName = new LinkedHashMap<>();

        for (final EnrichmentSource<?, ?, ?, ?> source: declared) {

            if (byName.putIfAbsent(source.definition().name(), source) != null) {

                throw new IllegalStateException("Two enrichment sources are named " + source.definition().name());
            }
        }

        if (byName.values().stream().anyMatch(source -> source.definition().fields().isEmpty())) {

            throw new IllegalStateException("An enrichment source declares no field the model may see.");
        }
        this.sources = Collections.unmodifiableMap(byName);
    }

    List<String> names() {

        return List.copyOf(sources.keySet());
    }

    Optional<EnrichmentSource<?, ?, ?, ?>> find(final String name) {

        return Optional.ofNullable(sources.get(name));
    }

    // The source of a batch job; a batch of a tenant-scoped source queued with no tenant is never run across tenants.
    EnrichmentSource<?, ?, ?, ?> ofJob(final Job job) {

        final EnrichmentSource<?, ?, ?, ?> source = sources.get(job.key());

        if (source == null) {

            throw new NonRetryableJobException("No enrichment source is declared for this batch.");
        }
        SourceTenancy.requireTenantOf(source.definition(), job);
        return source;
    }
}
