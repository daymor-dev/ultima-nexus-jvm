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

package dev.daymor.ultimanexus.jvm.processor.common.validate;

import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceTypeRef;

/**
 * Finds whether an inverse collection has an owning side to serve the reads
 * declared on it.
 *
 * <p>
 * A read declared on an inverse collection is served by the owning side, which
 * holds the key — so it is inert only when no field on the element type is the
 * one {@code mappedBy} names, pointing back at the declaring type. Whether that
 * owning side can actually serve the read is its own entity's to report, since
 * only it knows which read surfaces it generates.
 * </p>
 *
 * {@snippet :
 *
 * if (!OwningSideLookup.serves(album, "tracks", tracksRelationship)) {
 *
 *     // FIND on Album.tracks generates nothing: no Track.album points back
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    RelationshipValidator
 * @since  0.9.0
 */
final class OwningSideLookup {

    private OwningSideLookup() {

        // Not instantiable
    }

    /**
     * Returns whether an owning field serves the reads declared on this
     * inverse collection.
     *
     * @param  owner the type declaring the inverse collection.
     * @param  field the inverse collection's name.
     * @param  rel   its relationship.
     * @return       whether an owning side points back.
     */
    static boolean serves(final SourceType owner, final String field, final RelationshipDescriptor rel) {

        if (rel.mappedBy().isEmpty() || !rel.isCollection()) {

            return false;
        }

        for (final SourceProperty property: owner.properties()) {

            if (property.simpleName().equals(field) && !property.type().typeArguments().isEmpty()) {

                return property.type()
                    .typeArguments()
                    .getFirst()
                    .declaration()
                    .map(element -> declaresBackReference(element, rel.mappedBy(), owner))
                    .orElse(false);
            }
        }
        return false;
    }

    private static
        boolean declaresBackReference(final SourceType element, final String mappedBy, final SourceType owner) {

        for (final SourceProperty candidate: element.properties()) {

            if (candidate.simpleName().equals(mappedBy) && pointsAt(candidate.type(), owner)) {

                return true;
            }
        }
        return false;
    }

    private static boolean pointsAt(final SourceTypeRef type, final SourceType owner) {

        return owner.qualifiedName().equals(type.qualifiedName())
            || !type.typeArguments().isEmpty()
                && owner.qualifiedName().equals(type.typeArguments().getFirst().qualifiedName());
    }
}
