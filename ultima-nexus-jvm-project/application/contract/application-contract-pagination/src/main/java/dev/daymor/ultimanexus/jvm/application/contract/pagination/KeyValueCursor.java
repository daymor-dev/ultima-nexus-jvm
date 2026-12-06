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

package dev.daymor.ultimanexus.jvm.application.contract.pagination;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Default immutable implementation of {@link PageRequest.Cursor}
 * holding an insertion-ordered, property-keyed map of key values.
 *
 * <p>
 * Construct via {@link PageRequest.Cursor#forKeyset(Map)} rather
 * than the canonical constructor. The keyset map's iteration order
 * reflects the originating sort order, so persistence adapters can
 * recover the property-to-value mapping required to rebuild a
 * keyset comparison.
 * </p>
 *
 * {@snippet :
 *
 * PageRequest.Cursor cursor = PageRequest.Cursor.forKeyset(Map.of(
 *
 *     "name", "Alice",
 *
 *     "id", 42L));
 * }
 *
 * @param  keyset The ordered keyset, indexed by property name.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
public record KeyValueCursor(Map<String, Object> keyset) implements PageRequest.Cursor {

    /**
     * Canonical constructor defensively copying the keyset and
     * preserving insertion order.
     */
    public KeyValueCursor {

        Objects.requireNonNull(keyset, "keyset");

        if (keyset.isEmpty()) {

            throw new IllegalArgumentException("cursor must have at least one key entry");
        }
        keyset = Collections.unmodifiableMap(new LinkedHashMap<>(keyset));
    }

    @Override
    public int size() {

        return keyset.size();
    }

    @Override
    public Object get(final int index) {

        return elements().get(index);
    }

    @Override
    public List<Object> elements() {

        return List.copyOf(keyset.values());
    }
}
