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

import java.util.List;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Registers the filter paths an entity gains from the relationships pointing at
 * it, from a language-neutral source model.
 *
 * <p>
 * Every inverse contributes its cheap {@code <inverse>.id} path; an inverse the
 * user marked traversable additionally contributes the owner's scalar leaves,
 * so a filter can reach one level deeper without the cost being paid by
 * entities that never asked for it.
 * </p>
 *
 * {@snippet :
 *
 * SourceInverseRelationshipPropertyFactory.register(target, resolver, extensions, sink, seenPaths);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SourceInverseRelationshipPropertyFactory {

    /** The identifier segment appended to every inverse path. */
    private static final String ID_SEGMENT = "id";

    private SourceInverseRelationshipPropertyFactory() {

        // Not instantiable
    }

    /**
     * Registers the inverse-relationship filter paths for the target entity.
     *
     * @param target     the entity whose filter request is being resolved
     * @param resolver   the round-scoped inverse-relationship resolver
     * @param extensions the SPI extension registry, used to skip nested
     *                   relationships when flattening deeper leaves
     * @param sink       the property list being populated
     * @param seenPaths  the de-duplication set shared with the query config
     */
    static void register(
        final SourceType target, final SourceInverseRelationshipResolver resolver,
        final EntityGenerationExtensions extensions, final List<QueryableProperty> sink, final Set<String> seenPaths) {

        for (final SourceInverseRelationship inverse: resolver.inversesOf(target)) {

            registerOne(inverse, extensions, sink, seenPaths);
        }
    }

    private static void registerOne(
        final SourceInverseRelationship inverse, final EntityGenerationExtensions extensions,
        final List<QueryableProperty> sink, final Set<String> seenPaths) {

        final String prefix = inverse.inversePathName();
        registerIdPath(inverse, prefix, sink, seenPaths);

        if (inverse.inverseTraversable()) {

            registerDeeperScalars(inverse.ownerSource(), extensions, prefix, sink, seenPaths);
        }
    }

    private static void registerIdPath(
        final SourceInverseRelationship inverse, final String prefix, final List<QueryableProperty> sink,
        final Set<String> seenPaths) {

        final String idPath = prefix + '.' + ID_SEGMENT;

        if (seenPaths.add(idPath)) {

            sink.add(new QueryableProperty(idPath, SourceTypeNameResolver.entityIdType(inverse.ownerSource()), false,
                PropertyOperatorCategoriser.IDENTITY_OPS, QueryableProperty.ShapeKind.INVERSE_RELATION));
        }
    }

    private static void registerDeeperScalars(
        final SourceType ownerSource, final EntityGenerationExtensions extensions, final String prefix,
        final List<QueryableProperty> sink, final Set<String> seenPaths) {

        for (final SourceProperty property: ownerSource.properties()) {

            registerDeeperLeaf(property, extensions, prefix, sink, seenPaths);
        }
    }

    private static void registerDeeperLeaf(
        final SourceProperty property, final EntityGenerationExtensions extensions, final String prefix,
        final List<QueryableProperty> sink, final Set<String> seenPaths) {

        if (ID_SEGMENT.equals(property.simpleName()) || !isScalarLeaf(property, extensions)) {

            return;
        }
        final String dottedPath = prefix + '.' + property.simpleName();

        if (seenPaths.add(dottedPath)) {

            sink.add(new QueryableProperty(dottedPath, property.type().typeName(), false,
                SourcePropertyOperatorCategoriser.categorise(property.type()),
                QueryableProperty.ShapeKind.INVERSE_RELATION));
        }
    }

    private static boolean isScalarLeaf(final SourceProperty property, final EntityGenerationExtensions extensions) {

        return SourceEntityTypeDetector.resolveEntityType(property.type(), extensions).isEmpty()
            && !SourceRelationshipTypes.isCollection(property.type());
    }
}
