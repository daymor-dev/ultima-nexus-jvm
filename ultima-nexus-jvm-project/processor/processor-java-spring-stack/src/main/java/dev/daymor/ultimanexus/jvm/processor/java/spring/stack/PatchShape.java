/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.ArrayList;
import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

/**
 * Shapes an entity's properties into the ones a partial update may carry.
 *
 * <p>
 * A partial must be able to leave a field out, and a primitive cannot be
 * left out: an absent {@code int position} arrives as {@code 0} and would be
 * written over the stored value by any merge that copied it. Boxing the
 * patch shape is what lets absence exist for such a field, which every
 * merge semantic then reads as "leave alone".
 * </p>
 *
 * {@snippet :
 *
 * List<PropertyDescriptor> partial = PatchShape.boxed(metadata.properties());
 * }
 *
 * @author Malcolm Rozé
 * @see    DtoArtefactWriter
 * @since  0.9.0
 */
final class PatchShape {

    private PatchShape() {

        // Not instantiable
    }

    /**
     * The same properties with every primitive component boxed.
     *
     * @param  properties the entity's properties as the write shape carries them.
     * @return            the properties as the patch shape carries them.
     */
    static List<PropertyDescriptor> boxed(final List<PropertyDescriptor> properties) {

        final List<PropertyDescriptor> result = new ArrayList<>(properties.size());

        for (final PropertyDescriptor property: properties) {

            if (property.type().isPrimitive()) {

                result.add(boxed(property));
            } else {

                result.add(property);
            }
        }

        return List.copyOf(result);
    }

    private static PropertyDescriptor boxed(final PropertyDescriptor property) {

        return new PropertyDescriptor(property.fieldName(), property.type().box(), property.annotations(),
            property.isEnum(), property.isEmbeddable(), property.isAutoEmbeddable(), property.relationship());
    }
}
