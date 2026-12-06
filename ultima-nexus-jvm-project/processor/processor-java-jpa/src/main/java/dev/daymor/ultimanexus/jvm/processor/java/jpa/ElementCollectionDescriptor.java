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

import com.squareup.javapoet.TypeName;

/**
 * Describes a record component that should be generated as a JPA
 * {@code @ElementCollection}.
 *
 * <p>
 * An {@link ElementCollectionDescriptor} is produced by the
 * {@code ElementCollectionResolver} when a component is a
 * {@code Set<T>}, {@code List<T>}, or {@code Collection<T>}
 * whose element type {@code T} is a JDK scalar / wrapper /
 * {@code String} / time / math type or an enum — i.e. a
 * "simple value collection" in JPA terms. Component-level
 * exclusion annotations (user-placed
 * {@code @ElementCollection}, {@code @Embedded}, any relationship
 * annotation, {@code @Convert}, etc.) suppress descriptor
 * creation.
 * </p>
 *
 * {@snippet :
 *
 * ElementCollectionDescriptor descriptor = new ElementCollectionDescriptor(
 *     ElementCollectionDescriptor.CollectionKind.SET, com.squareup.javapoet.ClassName.get(String.class), false);
 * }
 *
 * @param  collectionKind the concrete collection shape
 *                        (declaration order preserved for
 *                        {@link CollectionKind#LIST LIST})
 * @param  elementType    the JavaPoet type of the element
 * @param  elementIsEnum  whether the element type is an enum —
 *                        controls emission of
 *                        {@code @Enumerated(STRING)}
 * @author                Malcolm Rozé
 * @since                 0.9.0
 */
public record ElementCollectionDescriptor(CollectionKind collectionKind, TypeName elementType, boolean elementIsEnum) {

    /** The concrete collection shape carried by the component. */
    public enum CollectionKind {

        /** {@code java.util.Set}. */
        SET,

        /** {@code java.util.List}. */
        LIST,

        /** {@code java.util.Collection}. */
        COLLECTION
    }
}
