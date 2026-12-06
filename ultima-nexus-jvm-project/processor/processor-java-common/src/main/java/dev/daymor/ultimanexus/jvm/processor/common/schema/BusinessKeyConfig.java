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

package dev.daymor.ultimanexus.jvm.processor.common.schema;

import java.util.List;
import java.util.Set;

/**
 * Resolved configuration for business keys (natural IDs) on a
 * source type.
 *
 * <p>
 * Business keys are discovered by scanning record components (or
 * fields) for either the framework's {@code @BusinessKey}
 * annotation or Hibernate's {@code @NaturalId} annotation.
 * {@code fieldNames} is declaration-ordered; {@code cached} is
 * {@code true} when any field opts into
 * {@code @BusinessKey(cached = true)}.
 * </p>
 *
 * {@snippet :
 *
 * BusinessKeyConfig config = BusinessKeyConfigResolver.resolve(typeElement);
 *
 * if (!config.isEmpty()) {
 *
 *     // emit @NaturalId on marked fields, @NaturalIdCache on the class if cached
 * }
 * }
 *
 * @param  fieldNames the record-component names marked as
 *                    business keys (declaration order)
 * @param  cached     whether to emit {@code @NaturalIdCache} at
 *                    class level
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
public record BusinessKeyConfig(List<String> fieldNames, boolean cached) {

    /** Empty configuration — no business keys present. */
    public static final BusinessKeyConfig EMPTY = new BusinessKeyConfig(List.of(), false);

    /**
     * Creates a business-key config with a defensive copy of
     * {@code fieldNames}.
     *
     * @param fieldNames the business-key field names
     * @param cached     the cached flag
     */
    public BusinessKeyConfig {

        fieldNames = List.copyOf(fieldNames);
    }

    /**
     * Returns whether no business keys were declared.
     *
     * @return {@code true} if {@link #fieldNames()} is empty
     */
    public boolean isEmpty() {

        return fieldNames.isEmpty();
    }

    /**
     * Returns whether the given field name is a business key.
     *
     * @param  fieldName the record-component name
     * @return           {@code true} if this field is a
     *                   business key
     */
    public boolean contains(final String fieldName) {

        return fieldNames.contains(fieldName);
    }

    /**
     * Returns the business-key field names as an immutable set
     * for fast membership testing.
     *
     * @return the business-key field names as a set
     */
    public Set<String> asSet() {

        return Set.copyOf(fieldNames);
    }
}
