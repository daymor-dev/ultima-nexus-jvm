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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import org.jspecify.annotations.Nullable;

/**
 * Resolved entity-specific data the PATCH-strategy op-groups need: an
 * enum field with a valid constant the suite can coerce to, an
 * embeddable field with a scalar {@code String} sub-field the suite
 * can target through a sub-path pointer, and the names of an ordered
 * {@code List<String>} and an unordered {@code Set<String>}
 * {@code @ElementCollection} field. Each is {@code null} when the
 * entity carries no such field shape.
 *
 * @param  enumField         the enum field name, or {@code null}
 * @param  enumValue         a valid enum constant name for the field
 * @param  embeddableField   the embedded field name, or {@code null}
 * @param  embeddableSub     a scalar {@code String} sub-field of the
 *                           embeddable
 * @param  embeddableValue   a sample value for the embeddable sub-field
 * @param  listField         the ordered {@code List<String>} collection
 *                           field name, or {@code null}
 * @param  setField          the unordered {@code Set<String>} collection
 *                           field name, or {@code null}
 * @param  relationshipField the relationship collection field name, or
 *                           {@code null}
 * @param  nestedCollection  the embeddable field plus its nested
 *                           {@code List<String>} element-collection
 *                           sub-field, or {@code null}
 * @author                   Malcolm Rozé
 * @since                    0.9.0
 */
@SuppressWarnings("checkstyle:RecordComponentNumber")
record PatchStrategyPlan(
    @Nullable String enumField, String enumValue, @Nullable String embeddableField, String embeddableSub,
    String embeddableValue, @Nullable String listField, @Nullable String setField, @Nullable String relationshipField,
    @Nullable NestedCollectionTarget nestedCollection) {

    /** Whether the entity carries a patchable enum field. */
    boolean hasEnum() {

        return enumField != null;
    }

    /** Whether the entity carries a patchable embeddable field. */
    boolean hasEmbeddable() {

        return embeddableField != null;
    }

    /** Whether the entity carries an ordered list collection field. */
    boolean hasList() {

        return listField != null;
    }

    /** Whether the entity carries an unordered set collection field. */
    boolean hasSet() {

        return setField != null;
    }

    /** Whether the entity carries a relationship collection field. */
    boolean hasRelationship() {

        return relationshipField != null;
    }

    /** Whether the entity carries an embeddable nested {@code List<String>} element-collection. */
    boolean hasNestedCollection() {

        return nestedCollection != null;
    }

    /**
     * An embeddable field paired with a nested {@code List<String>}
     * {@code @ElementCollection} sub-field — the target of the nested
     * collection PATCH suite.
     *
     * @param  embeddableField the embeddable field name (for example
     *                         {@code address})
     * @param  listSubField    the nested list sub-field name (for
     *                         example {@code phoneNumbers})
     * @author                 Malcolm Rozé
     * @since                  0.9.0
     */
    record NestedCollectionTarget(String embeddableField, String listSubField) {}
}
