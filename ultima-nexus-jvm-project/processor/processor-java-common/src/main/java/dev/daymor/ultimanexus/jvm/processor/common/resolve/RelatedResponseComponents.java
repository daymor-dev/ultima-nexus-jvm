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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

/**
 * Retypes a response record's to-one components to the related entity's own
 * response record.
 *
 * <p>
 * A to-one component declared as the related source type publishes that
 * entity's declared shape rather than the shape it chose to expose. The
 * substitution keeps the wire honest: the related entity's response record is
 * what its own {@code @RestrictedField} and masking rules were applied to, so
 * reaching it through a relationship yields the same components as fetching it
 * directly.
 * </p>
 *
 * <p>
 * Only to-one relationships are considered. A to-many never becomes a component
 * in the first place — membership resolution excludes it so the collection is
 * reached through its sub-resource — and a component whose related entity
 * declares no distinct response shape is left as declared.
 * </p>
 *
 * {@snippet :
 *
 * List<PropertyDescriptor> onTheWire = RelatedResponseComponents.retyped(properties, relatedResponseTypes);
 * }
 *
 * @author Malcolm Rozé
 * @see    RelatedResponseTypes
 * @since  0.9.0
 */
public final class RelatedResponseComponents {

    /** The properties argument name, for the null check's message. */
    private static final String PROPERTIES_ARG = "properties";

    /** The resolver argument name, for the null check's message. */
    private static final String RELATED_ARG = "related";

    private RelatedResponseComponents() {

        // Not instantiable
    }

    /**
     * Returns the properties with every resolvable to-one component retyped to
     * the related entity's response record.
     *
     * @param  properties the response record's components.
     * @param  related    the response record each related entity declares.
     * @return            the properties to write, unchanged when nothing resolves.
     */
    public static List<PropertyDescriptor> retyped(
        final List<PropertyDescriptor> properties, final RelatedResponseTypes related) {

        Objects.requireNonNull(properties, PROPERTIES_ARG);
        Objects.requireNonNull(related, RELATED_ARG);

        if (!related.known()) {

            return properties;
        }
        final List<PropertyDescriptor> retyped = new ArrayList<>(properties.size());
        boolean changed = false;

        for (final PropertyDescriptor property: properties) {

            final @Nullable ClassName response = responseFor(property, related);

            if (response == null) {

                retyped.add(property);
            } else {

                retyped.add(withType(property, response));
                changed = true;
            }
        }

        if (!changed) {

            return properties;
        }

        return List.copyOf(retyped);
    }

    /**
     * Returns only the properties {@link #retyped} would have retyped.
     *
     * <p>
     * A caller that has to name those components separately — a reverse mapping
     * cannot rebuild a domain object out of a response record — needs the same
     * answer the retyping used, not a second guess at it.
     * </p>
     *
     * @param  properties the response record's components.
     * @param  related    the response record each related entity declares.
     * @return            the retypable properties, in declaration order.
     */
    public static List<PropertyDescriptor> retypedOnly(
        final List<PropertyDescriptor> properties, final RelatedResponseTypes related) {

        Objects.requireNonNull(properties, PROPERTIES_ARG);
        Objects.requireNonNull(related, RELATED_ARG);

        final List<PropertyDescriptor> retypable = new ArrayList<>();

        for (final PropertyDescriptor property: properties) {

            if (responseFor(property, related) != null) {

                retypable.add(property);
            }
        }
        return List.copyOf(retypable);
    }

    private static @Nullable
        ClassName responseFor(final PropertyDescriptor property, final RelatedResponseTypes related) {

        // A parameterised or primitive type is never a to-one target, so the pattern both narrows to
        // the swappable case and proves the conversion, which a separate predicate could not.
        if (!property.isRelationship()
            || !property.relationship().isToOne()
            || !(property.type() instanceof final ClassName declared)) {

            return null;
        }
        final @Nullable ClassName response = related.responseFor(declared);

        // An entity whose response record IS its source type needs no swap, and swapping a component
        // onto its own type would be a no-op that still reports the record as changed.
        if (declared.equals(response)) {

            return null;
        }

        return response;
    }

    private static PropertyDescriptor withType(final PropertyDescriptor property, final ClassName type) {

        return new PropertyDescriptor(property.fieldName(), type, property.annotations(), property.isEnum(),
            property.isEmbeddable(), property.isAutoEmbeddable(), property.relationship());
    }
}
