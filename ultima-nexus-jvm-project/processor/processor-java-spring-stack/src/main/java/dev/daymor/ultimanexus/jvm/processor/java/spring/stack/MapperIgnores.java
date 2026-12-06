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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.ArrayList;
import java.util.List;

import dev.daymor.ultimanexus.jvm.annotation.DtoTarget;
import dev.daymor.ultimanexus.jvm.processor.common.DtoMembership;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.RelatedResponseComponents;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.RelatedResponseTypes;

/**
 * Names the domain properties a generated mapper direction must ignore.
 *
 * <p>
 * MapStruct fails the build on any target property it cannot map, so every
 * component a record deliberately omits has to be named. Getting this wrong does
 * not produce a subtly wrong mapper — it produces a compile error in generated
 * code the consumer did not write and cannot edit.
 * </p>
 *
 * {@snippet :
 *
 * List<String> ignores = MapperIgnores.forReverseOf(properties, membership, relatedResponseTypes);
 * }
 *
 * @author Malcolm Rozé
 * @see    DtoArtefactWriter
 * @since  0.9.0
 */
final class MapperIgnores {

    private MapperIgnores() {

        // Not instantiable
    }

    /**
     * Names what the reverse of a response mapping cannot rebuild.
     *
     * <p>
     * Two groups: the components the response record omits, and the to-one
     * components it publishes as the related entity's response record. The second
     * cannot be mapped back at all — that record omits the related entity's own
     * collections — and a write names its relationships through its request
     * shape, so nothing needs the reverse to reconstruct them.
     * </p>
     *
     * @param  properties           the record's components.
     * @param  membership           which components each target includes.
     * @param  relatedResponseTypes the response record each related entity declares.
     * @return                      the property names to ignore.
     */
    static List<String> forReverseOf(
        final List<PropertyDescriptor> properties, final DtoMembership membership,
        final RelatedResponseTypes relatedResponseTypes) {

        final List<String> ignores = forTarget(properties, membership, DtoTarget.RESPONSE);

        if (!relatedResponseTypes.known()) {

            return ignores;
        }
        final List<String> withRetyped = new ArrayList<>(ignores);

        for (final PropertyDescriptor property: RelatedResponseComponents.retypedOnly(properties,
            relatedResponseTypes)) {

            if (!withRetyped.contains(property.fieldName())) {

                withRetyped.add(property.fieldName());
            }
        }
        return withRetyped;
    }

    /**
     * Names the components the given target omits.
     *
     * @param  properties the record's components.
     * @param  membership which components each target includes.
     * @param  target     the direction being written.
     * @return            the property names to ignore.
     */
    static List<String> forTarget(
        final List<PropertyDescriptor> properties, final DtoMembership membership, final DtoTarget target) {

        final List<String> omitted = new ArrayList<>();

        for (final PropertyDescriptor property: properties) {

            if (!membership.includesIn(property.fieldName(), target)) {

                omitted.add(property.fieldName());
            }
        }
        return omitted;
    }
}
