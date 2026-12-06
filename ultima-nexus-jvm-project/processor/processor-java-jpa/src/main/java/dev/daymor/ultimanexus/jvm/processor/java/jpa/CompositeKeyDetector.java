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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Detects {@code @CompositeKey}-annotated record components on a
 * type element and returns them as ordered key components.
 *
 * {@snippet :
 *
 * List<CompositeKeyClassGenerator.KeyComponent> keys = CompositeKeyDetector.detect(type);
 *
 * if (keys.size() >= 2) {
 *
 *     // Generate composite key class
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class CompositeKeyDetector {

    /** The FQN of the {@code @CompositeKey} annotation. */
    private static final String COMPOSITE_KEY_FQN = "dev.daymor.ultimanexus.jvm.annotation.CompositeKey";

    /** The order attribute name. */
    private static final String ORDER_ATTR = "order";

    private CompositeKeyDetector() {}

    /**
     * Detects composite key components on the given type element.
     *
     * <p>
     * Scans record components for {@code @CompositeKey}, orders
     * them by the {@code order} attribute (then by declaration
     * order), and returns them as key components.
     * </p>
     *
     * {@snippet :
     *
     * List<CompositeKeyClassGenerator.KeyComponent> keys = CompositeKeyDetector.detect(type);
     * }
     *
     * @param  type the declaration to scan
     * @return      the composite key components (empty if
     *              none found)
     */
    public static List<CompositeKeyClassGenerator.KeyComponent> detect(final SourceType type) {

        final List<OrderedComponent> ordered = new ArrayList<>();
        int declarationIndex = 0;

        for (final SourceProperty property: type.properties()) {

            final Optional<SourceAnnotation> mirror = property.annotation(COMPOSITE_KEY_FQN);

            if (mirror.isPresent()) {

                ordered.add(new OrderedComponent(readOrder(mirror.get()), declarationIndex, property.simpleName(),
                    property.type().typeName()));
            }
            declarationIndex++;
        }

        ordered.sort(Comparator.comparingInt(OrderedComponent::order).thenComparingInt(OrderedComponent::index));

        return ordered.stream().map(o -> new CompositeKeyClassGenerator.KeyComponent(o.fieldName(), o.type())).toList();
    }

    private static int readOrder(final SourceAnnotation annotation) {

        return annotation.intValue(ORDER_ATTR).orElse(0);
    }

    /**
     * Internal record for sorting by order then declaration index.
     *
     * @param order     the explicit order attribute
     * @param index     the declaration index
     * @param fieldName the field name
     * @param type      the field type
     */
    private record OrderedComponent(int order, int index, String fieldName, TypeName type) {}
}
