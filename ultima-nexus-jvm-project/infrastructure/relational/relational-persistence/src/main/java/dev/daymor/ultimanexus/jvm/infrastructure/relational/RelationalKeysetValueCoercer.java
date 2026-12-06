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

package dev.daymor.ultimanexus.jvm.infrastructure.relational;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.core.convert.ConversionService;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.mapping.RelationalPersistentProperty;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;

/**
 * Retypes a decoded cursor's keyset values to match the columns they are
 * compared against.
 *
 * <p>
 * A cursor token round-trips its keyset through JSON, which has no type for a
 * {@link java.util.UUID} or a temporal value — every such key comes back as a
 * {@code String}. The keyset predicate would then compare that string against a
 * typed column in an order the query's {@code ORDER BY} does not share, so a
 * cursor walk drops or repeats the rows that tie on the earlier sort keys. This
 * coercer converts each keyset value to its mapped property type before the
 * predicate is built, so the comparison and the ordering agree.
 * </p>
 *
 * {@snippet :
 *
 * PageRequest.Cursor typed = new RelationalKeysetValueCoercer(mappedEntity, conversionService).coerce(cursor);
 * }
 *
 * @author Malcolm Rozé
 * @see    RelationalCriteriaFactory
 * @since  0.9.0
 */
public final class RelationalKeysetValueCoercer {

    /** The mapped entity the keyset columns belong to. */
    private final RelationalPersistentEntity<?> entity;

    /** The service converting a decoded value to its property type. */
    private final ConversionService conversionService;

    /**
     * Creates a coercer bound to a converter and the mapped entity type whose
     * columns the keyset addresses.
     *
     * @param mappedEntity the mapped entity the keyset columns belong to.
     * @param converter    the service converting a decoded value to its
     *                     property type.
     */
    public RelationalKeysetValueCoercer(
        final RelationalPersistentEntity<?> mappedEntity, final ConversionService converter) {

        this.entity = mappedEntity;
        this.conversionService = converter;
    }

    /**
     * Returns a copy of the cursor whose keyset values are retyped to their
     * mapped property types, preserving key order.
     *
     * @param  cursor the decoded cursor whose keyset values are strings.
     * @return        a cursor with each value converted to its property type.
     */
    public PageRequest.Cursor coerce(final PageRequest.Cursor cursor) {

        final Map<String, Object> coerced = new LinkedHashMap<>();

        for (final Map.Entry<String, Object> key: cursor.keyset().entrySet()) {

            coerced.put(key.getKey(), coerceValue(key.getKey(), key.getValue()));
        }
        return PageRequest.Cursor.forKeyset(coerced);
    }

    private Object coerceValue(final String property, final Object value) {

        final RelationalPersistentProperty persistentProperty = entity.getPersistentProperty(property);

        if (persistentProperty == null || persistentProperty.getType().isInstance(value)) {

            return value;
        }
        return conversionService.convert(value, persistentProperty.getType());
    }
}
