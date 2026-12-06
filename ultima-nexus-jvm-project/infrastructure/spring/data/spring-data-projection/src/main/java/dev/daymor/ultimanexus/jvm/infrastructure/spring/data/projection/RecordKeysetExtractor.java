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

import java.lang.reflect.RecordComponent;

import org.jspecify.annotations.Nullable;

/**
 * {@link KeysetExtractor} that reads typed projection records by
 * walking their canonical record components.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class RecordKeysetExtractor implements KeysetExtractor<Object> {

    /** Shared singleton; the extractor holds no state. */
    static final RecordKeysetExtractor INSTANCE = new RecordKeysetExtractor();

    private RecordKeysetExtractor() {

        // Singleton via INSTANCE
    }

    @Override
    public @Nullable Object read(final Object row, final String propertyPath) {

        final String topComponent = KeysetExtractor.topComponent(propertyPath);
        final RecordComponent[] components = row.getClass().getRecordComponents();

        if (components == null) {

            return null;
        }

        for (final RecordComponent component: components) {

            if (component.getName().equals(topComponent)) {

                return invokeAccessor(component, row);
            }
        }
        return null;
    }

    private static @Nullable Object invokeAccessor(final RecordComponent component, final Object row) {

        try {

            return component.getAccessor().invoke(row);
        } catch (final ReflectiveOperationException ex) {

            throw new IllegalStateException("Failed to read keyset property '" + component.getName() + "' from " + row,
                ex);
        }
    }
}
