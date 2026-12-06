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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

/**
 * Computes the transitive set of embeddable value-objects reachable
 * from an entity's property catalog — used by
 * {@link JsonPatchWalkerEmitter} to drive per-embeddable walker
 * emission.
 *
 * <p>
 * The traversal is deterministic: properties are visited in their
 * declared order and embeddable types are inserted into a
 * {@link LinkedHashMap} on first encounter, preserving the parent-
 * first / declared-order traversal that the walker emitter relies
 * on for stable code generation.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    JsonPatchWalkerEmitter
 * @since  0.9.0
 */
final class EmbeddableReachability {

    private EmbeddableReachability() {

        // Not instantiable
    }

    /**
     * Returns the deterministic list of embeddable types reachable
     * from the given entity property catalog.
     *
     * @param  properties the entity's applicable properties
     *                    (collection relationships included).
     * @param  lookup     the property → embeddable lookup function
     *                    used to resolve each property's embeddable
     *                    type (or {@code null}).
     * @return            the reachable embeddables in deterministic
     *                    iteration order.
     */
    static List<EmbeddableTypeInfo> compute(
        final List<PropertyDescriptor> properties, final JsonPatchEmbeddableCases.EmbeddableLookup lookup) {

        final Map<ClassName, EmbeddableTypeInfo> reached = new LinkedHashMap<>();

        for (final PropertyDescriptor property: properties) {

            collectEmbeddable(property, reached, lookup);
        }
        return new ArrayList<>(reached.values());
    }

    private static void collectEmbeddable(
        final PropertyDescriptor property, final Map<ClassName, EmbeddableTypeInfo> reached,
        final JsonPatchEmbeddableCases.EmbeddableLookup lookup) {

        final EmbeddableTypeInfo info = lookup.lookup(property);

        if (info == null || reached.containsKey(info.generatedClassName())) {

            return;
        }
        reached.put(info.generatedClassName(), info);

        for (final PropertyDescriptor nested: info.properties()) {

            if (!isCollectionRelationship(nested)) {

                collectEmbeddable(nested, reached, lookup);
            }
        }
    }

    private static boolean isCollectionRelationship(final PropertyDescriptor property) {

        return property.isRelationship() && property.relationship().isCollection();
    }
}
