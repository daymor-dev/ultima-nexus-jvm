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

package dev.daymor.ultimanexus.jvm.processor.common;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.annotation.DtoTarget;

/**
 * Resolved per-field DTO membership for a single user-annotated
 * source type.
 *
 * <p>
 * Each entry maps a property's field name to the set of DTO targets
 * that field appears in. The order of the field-name keys mirrors
 * the source declaration order ({@link LinkedHashMap}), so generators
 * iterating membership emit DTO components in stable order. The
 * target sets are also order-preserving ({@link LinkedHashSet}) for
 * the same reason — generators that emit per-target literals get
 * deterministic output across builds.
 * </p>
 *
 * <p>
 * Empty target sets are explicitly allowed and represent fields
 * that are entity-only (excluded from every DTO).
 * </p>
 *
 * {@snippet :
 *
 * DtoMembership membership = DtoMembershipResolver.resolve(...);
 *
 * if (membership.includesIn("password", DtoTarget.REQUEST)) {
 *
 *     // emit the field on the request DTO
 * }
 * }
 *
 * @param  byField map from field name to the set of targets the
 *                 field appears in; ordering is preserved on both
 *                 the map and the value sets
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
public record DtoMembership(Map<String, Set<DtoTarget>> byField) {

    /**
     * Canonical constructor that defensively wraps the inputs in
     * order-preserving unmodifiable collections.
     *
     * @param byField the per-field target sets
     */
    public DtoMembership {

        byField = Collections.unmodifiableMap(deepCopyPreservingOrder(byField));
    }

    private static Map<String, Set<DtoTarget>> deepCopyPreservingOrder(final Map<String, Set<DtoTarget>> source) {

        final Map<String, Set<DtoTarget>> copy = new LinkedHashMap<>(source.size());
        source.forEach((key, value) -> copy.put(key, Collections.unmodifiableSet(new LinkedHashSet<>(value))));
        return copy;
    }

    /**
     * Returns whether the given field appears in the given DTO
     * target.
     *
     * @param  fieldName the source field name
     * @param  target    the DTO target
     * @return           {@code true} if the field is included in the
     *                   given target; {@code false} if the field is
     *                   excluded or unknown
     */
    public boolean includesIn(final String fieldName, final DtoTarget target) {

        final Set<DtoTarget> targets = byField.get(fieldName);
        return targets != null && targets.contains(target);
    }
}
