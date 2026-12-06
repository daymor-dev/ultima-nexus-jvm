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
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.ai.MetadataFilter;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorCatalogPort;

/**
 * The reactive catalog of a fake store, and nothing else.
 *
 * @param  store the fake store.
 * @author       Malcolm Rozé
 */
record DelegatingCatalog(FakeVectors store) implements ReactiveVectorCatalogPort {

    @Override
    public Flow.Publisher<List<String>> ids(final MetadataFilter filter) {

        return store.ids(filter);
    }

    @Override
    public
        Flow.Publisher<List<String>> ids(final MetadataFilter filter, final @Nullable String after, final int limit) {

        return store.ids(filter, after, limit);
    }

    @Override
    public Flow.Publisher<Map<String, Map<String, Object>>> metadata(
        final @Nullable String tenant, final List<String> ids) {

        return store.metadata(tenant, ids);
    }

    @Override
    public Flow.Publisher<Long> count(final MetadataFilter filter) {

        return store.count(filter);
    }
}
