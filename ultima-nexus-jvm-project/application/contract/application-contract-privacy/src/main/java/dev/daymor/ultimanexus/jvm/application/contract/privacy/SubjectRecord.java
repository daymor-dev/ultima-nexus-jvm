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

package dev.daymor.ultimanexus.jvm.application.contract.privacy;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * One row of a subject's data, as it appears in an access export.
 *
 * <p>
 * A subject record names the entity the data came from, that row's
 * identifier, and the personal values it holds. Only fields marked as
 * personal data appear: an access request asks what the controller holds
 * about the person, not for a dump of the table.
 * </p>
 *
 * <p>
 * The values are carried as a plain attribute map rather than the entity
 * type, so the export stays neutral over the persistence backend and
 * serializes uniformly — and so a field restriction the caller is subject
 * to can be applied to the map before it is rendered.
 * </p>
 *
 * {@snippet :
 * SubjectRecord record
 *     = SubjectRecord.of("Order", orderId.toString(), Map.of("deliveryAddress", "12 Rue de la Paix, Paris"));
 *
 * renderRow(record.entityType(), record.values());
 * }
 *
 * @param  entityType the simple name of the entity this row came from,
 *                    never {@code null} or blank.
 * @param  entityId   the row's identifier rendered as text, never
 *                    {@code null} or blank.
 * @param  values     the personal field values held in this row —
 *                    iteration-stable and unmodifiable.
 * @author            Malcolm Rozé
 * @see               SubjectExport
 * @since             0.9.0
 */
public record SubjectRecord(String entityType, String entityId, Map<String, @Nullable Object> values) {

    /**
     * Creates a subject record, rejecting a {@code null} or blank entity
     * type or identifier and defensively copying the values.
     *
     * @param entityType the entity's simple name.
     * @param entityId   the row's identifier as text.
     * @param values     the personal field values.
     */
    public SubjectRecord {

        Objects.requireNonNull(entityType, "entityType");
        Objects.requireNonNull(entityId, "entityId");
        Objects.requireNonNull(values, "values");

        if (entityType.isBlank()) {

            throw new IllegalArgumentException("entityType must not be blank");
        }

        if (entityId.isBlank()) {

            throw new IllegalArgumentException("entityId must not be blank");
        }
        // A personal field may legitimately hold null (it was never supplied, or a previous erasure cleared it),
        // which Map.copyOf rejects, and the exported order must match the entity's declaration order — so neither
        // Map.copyOf nor Map.of applies.
        values = Collections.unmodifiableMap(new LinkedHashMap<>(values));
    }

    /**
     * Creates a subject record.
     *
     * @param  entityType the entity's simple name.
     * @param  entityId   the row's identifier as text.
     * @param  values     the personal field values.
     * @return            the subject record.
     */
    public static
        SubjectRecord of(final String entityType, final String entityId, final Map<String, @Nullable Object> values) {

        return new SubjectRecord(entityType, entityId, values);
    }
}
