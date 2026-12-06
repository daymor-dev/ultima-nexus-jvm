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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.semanticsearch;

import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.ai.MetadataFilter;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorCatalogPort;

/**
 * A blocking catalog holding one document without metadata.
 *
 * @param  id the identifier of the document.
 * @author    Malcolm Rozé
 */
record OneStoredCatalog(String id) implements VectorCatalogPort {

    @Override
    public List<String> ids(final MetadataFilter filter) {

        return List.of(id);
    }

    @Override
    public List<String> ids(final MetadataFilter filter, final @Nullable String after, final int limit) {

        if (after == null) {

            return List.of(id);
        }
        return List.of();
    }

    @Override
    public Map<String, Map<String, Object>> metadata(final @Nullable String tenant, final List<String> ids) {

        if (ids.contains(id)) {

            return Map.of(id, Map.of());
        }
        return Map.of();
    }

    @Override
    public long count(final MetadataFilter filter) {

        return 1;
    }
}
