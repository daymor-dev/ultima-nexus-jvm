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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.projection;

import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * {@link KeysetExtractor} that reads {@link Map}-shaped tuple
 * rows produced by the on-the-fly {@code ?fields=} resolver.
 *
 * <p>
 * The on-the-fly resolver keys its result map by the same
 * dotted form the {@code Sort.Order} carries (the field name
 * from {@code ?fields=}), so the full path is looked up
 * directly via {@link Map#get(Object)}. When the request asks
 * to sort by a column it did not project — i.e. the map has no
 * value for that key — the extractor returns {@code null};
 * cursor pagination then carries a {@code null} keyset value,
 * which the cursor-decoder handles like any other null-keyed
 * row.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class MapKeysetExtractor implements KeysetExtractor<Map<String, Object>> {

    /** Shared singleton; the extractor holds no state. */
    static final MapKeysetExtractor INSTANCE = new MapKeysetExtractor();

    private MapKeysetExtractor() {

        // Singleton via INSTANCE
    }

    @Override
    public @Nullable Object read(final Map<String, Object> row, final String propertyPath) {

        return row.get(propertyPath);
    }
}
