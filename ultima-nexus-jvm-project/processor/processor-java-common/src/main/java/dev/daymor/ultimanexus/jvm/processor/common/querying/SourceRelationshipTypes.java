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

package dev.daymor.ultimanexus.jvm.processor.common.querying;

import java.util.Optional;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.source.SourceTypeRef;

/**
 * Recognises the collection shapes a plural-side relationship may take, from a
 * language-neutral type reference.
 *
 * <p>
 * Only the three container types the framework maps as a relationship are
 * accepted; a field of any other collection type is a scalar as far as the
 * inverse graph is concerned.
 * </p>
 *
 * {@snippet :
 *
 * Optional<SourceTypeRef> element = SourceRelationshipTypes.collectionElement(property.type());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SourceRelationshipTypes {

    /** Collection container FQNs that signal a plural-side relationship. */
    private static final Set<String> COLLECTION_CONTAINER_FQNS
        = Set.of("java.util.Collection", "java.util.Set", "java.util.List");

    private SourceRelationshipTypes() {

        // Not instantiable
    }

    /**
     * Indicates whether the reference names one of the recognised collection
     * containers.
     *
     * @param  typeRef the referenced type
     * @return         {@code true} when it is a recognised collection
     */
    static boolean isCollection(final SourceTypeRef typeRef) {

        return COLLECTION_CONTAINER_FQNS.contains(typeRef.qualifiedName());
    }

    /**
     * Returns the element type of a recognised collection.
     *
     * @param  typeRef the referenced type
     * @return         the element type, or empty when the reference is not a
     *                 recognised collection or names no type argument
     */
    static Optional<SourceTypeRef> collectionElement(final SourceTypeRef typeRef) {

        if (!isCollection(typeRef)) {

            return Optional.empty();
        }
        return typeRef.typeArguments().stream().findFirst();
    }
}
