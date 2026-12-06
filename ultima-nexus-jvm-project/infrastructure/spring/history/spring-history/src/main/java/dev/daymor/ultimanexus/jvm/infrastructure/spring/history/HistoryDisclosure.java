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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.history;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.UnaryOperator;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.MaskApplier;
import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryRecord;
import dev.daymor.ultimanexus.jvm.application.contract.security.FieldDisclosure;
import dev.daymor.ultimanexus.jvm.application.contract.security.FieldDisclosureDecisions;

/**
 * Applies the caller's field restrictions to one recorded revision.
 *
 * <p>
 * The single place a revision is filtered for a reader, so the blocking
 * {@link DisclosingHistoryPort} and the reactive
 * {@code ReactiveDisclosingHistoryPort} disclose identically rather than
 * carrying two copies of the rule. A trail records an entity's real
 * values — a trail of masked values would be useless to the auditors it
 * exists for — so the mask or omission is applied when the revision is
 * read, and it is the same decision the serializers make for a normal
 * read, so history cannot become a way to read around a field restriction.
 * </p>
 *
 * {@snippet :
 *
 * HistoryDisclosure disclosure = new HistoryDisclosure(decisions, Map.of("Order", OrderResponse.class));
 *
 * HistoryRecord visible = disclosure.apply(recorded);
 * }
 *
 * @author Malcolm Rozé
 * @see    FieldDisclosureDecisions
 * @since  0.9.0
 */
public final class HistoryDisclosure implements UnaryOperator<HistoryRecord> {

    /** The shared rule deciding what the caller may see of a field. */
    private final FieldDisclosureDecisions decisions;

    /** The audited entity simple name to the registered type carrying its field restrictions. */
    private final Map<String, Class<?>> restrictedTypes;

    /**
     * Creates a disclosure over the given decisions and registered types.
     *
     * @param fieldDisclosureDecisions the shared disclosure rule, never
     *                                 {@code null}.
     * @param restrictedTypes          the audited entity simple name to the
     *                                 type carrying its field restrictions,
     *                                 never {@code null}.
     */
    public HistoryDisclosure(
        final FieldDisclosureDecisions fieldDisclosureDecisions, final Map<String, Class<?>> restrictedTypes) {

        this.decisions = Objects.requireNonNull(fieldDisclosureDecisions, "fieldDisclosureDecisions");
        this.restrictedTypes = Map.copyOf(Objects.requireNonNull(restrictedTypes, "restrictedTypes"));
    }

    @Override
    public HistoryRecord apply(final HistoryRecord record) {

        final Class<?> restrictedType = restrictedTypes.get(record.entityType());

        if (restrictedType == null || record.state().isEmpty()) {

            return record;
        }
        final Map<String, @Nullable Object> visible = new LinkedHashMap<>();

        for (final Map.Entry<String, @Nullable Object> field: record.state().entrySet()) {

            applyDisclosure(visible, restrictedType, field);
        }
        return new HistoryRecord(record.ref(), record.revision(), record.kind(), record.changedBy(), record.changedAt(),
            visible);
    }

    private void applyDisclosure(
        final Map<String, @Nullable Object> visible, final Class<?> restrictedType,
        final Map.Entry<String, @Nullable Object> field) {

        final FieldDisclosure disclosure = decisions.decide(restrictedType, field.getKey());

        if (disclosure == FieldDisclosure.HIDDEN) {

            return;
        }

        if (disclosure == FieldDisclosure.MASKED) {

            final MaskStrategy mask = decisions.maskOf(restrictedType, field.getKey());

            if (mask != null) {

                visible.put(field.getKey(), MaskApplier.apply(asText(field.getValue()), mask));
                return;
            }
        }
        visible.put(field.getKey(), field.getValue());
    }

    @Nullable
    private static String asText(final @Nullable Object value) {

        if (value == null) {

            return null;
        }
        return String.valueOf(value);
    }
}
