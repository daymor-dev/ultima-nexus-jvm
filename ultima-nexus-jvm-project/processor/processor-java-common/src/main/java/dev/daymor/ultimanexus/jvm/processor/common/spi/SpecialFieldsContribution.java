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

package dev.daymor.ultimanexus.jvm.processor.common.spi;

import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

/**
 * Special-field contribution produced by
 * {@link EntityGenerationExtension#contributeSpecialFields}.
 *
 * <p>
 * Extensions use this to contribute fields that are not user-declared
 * properties — for instance auditing timestamps, soft-delete flags,
 * optimistic-lock versions, or full-text search columns. The returned
 * fields, getters, builder properties and entity listeners are merged
 * into the generated entity by the base processor.
 * </p>
 *
 * {@snippet :
 *
 * SpecialFieldsContribution contribution = new SpecialFieldsContribution(List.of(versionField), List.of(versionGetter),
 *     List.of(versionProperty), List.of());
 * }
 *
 * @param  fields            the additional field specs to emit on
 *                           the entity, in declaration order
 * @param  getters           the additional method specs to emit
 *                           (typically accessor methods)
 * @param  builderProperties property descriptors to include in the
 *                           Lombok builder (usually mirrors
 *                           {@code fields})
 * @param  entityListeners   class names to contribute to the
 *                           entity's {@code @EntityListeners}
 *                           aggregate annotation
 * @author                   Malcolm Rozé
 * @since                    0.9.0
 */
public record SpecialFieldsContribution(
    List<FieldSpec> fields, List<MethodSpec> getters, List<PropertyDescriptor> builderProperties,
    List<ClassName> entityListeners) {

    /** An empty contribution — the default returned by no-op extensions. */
    public static final SpecialFieldsContribution NONE
        = new SpecialFieldsContribution(List.of(), List.of(), List.of(), List.of());

    /**
     * Creates a contribution with defensive copies of all lists.
     *
     * @param fields            the field specs
     * @param getters           the getter method specs
     * @param builderProperties the builder property descriptors
     * @param entityListeners   the entity-listener class names
     */
    public SpecialFieldsContribution {

        fields = List.copyOf(fields);
        getters = List.copyOf(getters);
        builderProperties = List.copyOf(builderProperties);
        entityListeners = List.copyOf(entityListeners);
    }

    /**
     * Returns whether this contribution has no fields, getters,
     * builder properties or entity listeners.
     *
     * @return {@code true} if every list is empty
     */
    public boolean isEmpty() {

        return fields.isEmpty() && getters.isEmpty() && builderProperties.isEmpty() && entityListeners.isEmpty();
    }
}
