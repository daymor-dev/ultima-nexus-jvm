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

package dev.daymor.ultimanexus.jvm.processor.common.privacy;

import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceTypeRef;

/**
 * Finds the field by which one entity references another.
 *
 * <p>
 * Deliberately blind to the relationship annotations. A privacy walk asks a
 * narrower question than a query-path walk — "can this entity's rows be
 * reached from that one at all" — so the owning side, the inverse side, and
 * a plain unannotated field are all equally valid answers. Skipping any of
 * them would drop personal data from an erasure.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    SubjectGraphScanner
 * @since  0.9.0
 */
final class PersonalReferenceWalker {

    /** How many type arguments a supported collection container declares. */
    private static final int SINGLE_TYPE_ARGUMENT = 1;

    /** The collection containers a to-many reference may be declared through. */
    private static final Set<String> COLLECTION_FQNS
        = Set.of("java.util.Collection", "java.util.Set", "java.util.List");

    private PersonalReferenceWalker() {

        // Not instantiable
    }

    /**
     * Returns the name of the field on {@code owner} that references
     * {@code target}, directly or through a collection.
     *
     * @param  owner  the entity being inspected.
     * @param  target the entity being referenced.
     * @return        the referencing field name, or {@code null} when
     *                {@code owner} holds no reference to {@code target}.
     */
    static @Nullable String referenceTo(final SourceType owner, final SourceType target) {

        for (final SourceProperty property: owner.properties()) {

            if (referencesTarget(property.type(), target)) {

                return property.simpleName();
            }
        }
        return null;
    }

    private static boolean referencesTarget(final SourceTypeRef typeRef, final SourceType target) {

        return isSameType(typeRef, target) || isSameType(collectionElementType(typeRef), target);
    }

    private static boolean isSameType(final @Nullable SourceTypeRef typeRef, final SourceType target) {

        return typeRef != null && typeRef.qualifiedName().equals(target.qualifiedName());
    }

    private static @Nullable SourceTypeRef collectionElementType(final SourceTypeRef typeRef) {

        if (!COLLECTION_FQNS.contains(typeRef.qualifiedName())) {

            return null;
        }
        final List<SourceTypeRef> arguments = typeRef.typeArguments();

        if (arguments.size() != SINGLE_TYPE_ARGUMENT) {

            return null;
        }
        return arguments.getFirst();
    }
}
