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

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceTypeRef;

/**
 * Walks an entity's properties and registers the filter paths each one
 * contributes, from a language-neutral source model.
 *
 * <p>
 * The walk is shape-driven. A scalar contributes itself; an embeddable
 * contributes its leaves under the owning name; a relationship contributes
 * either its identifier or, when the user opted in, the target's leaves; a
 * collection contributes cardinality operators and, again only on opt-in, its
 * element leaves. Traversal stops after one hop in every direction, so a cyclic
 * model cannot produce an unbounded surface.
 * </p>
 *
 * {@snippet :
 *
 * new SourceQueryablePropertyWalker(extensions).walk(entity, entity, sink, seenPaths, "", false);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SourceQueryablePropertyWalker {

    /** The identifier property, excluded from the top-level surface. */
    private static final String ID_PROPERTY = "id";

    /** The registered persistence extensions, driving entity and embeddable classification. */
    private final EntityGenerationExtensions extensions;

    /**
     * Creates a walker bound to the round's extension registry.
     *
     * @param entityExtensions the registered persistence extensions
     */
    SourceQueryablePropertyWalker(final EntityGenerationExtensions entityExtensions) {

        this.extensions = entityExtensions;
    }

    /**
     * Walks the type's properties, appending every registered path to the sink.
     *
     * @param type             the type whose properties are walked
     * @param rootType         the entity the walk started from, used to stop
     *                         self-referential traversal
     * @param sink             the property list being populated
     * @param seenPaths        the de-duplication set shared with the query config
     * @param pathPrefix       the dotted prefix every registered path carries
     * @param insideCollection whether the walk is already inside a collection
     */
    void walk(
        final SourceType type, final SourceType rootType, final List<QueryableProperty> sink,
        final Set<String> seenPaths, final String pathPrefix, final boolean insideCollection) {

        for (final SourceProperty property: type.properties()) {

            register(property, rootType, sink, seenPaths, pathPrefix, insideCollection);
        }
    }

    private void register(
        final SourceProperty property, final SourceType rootType, final List<QueryableProperty> sink,
        final Set<String> seenPaths, final String pathPrefix, final boolean insideCollection) {

        final String name = property.simpleName();

        if (ID_PROPERTY.equals(name) && pathPrefix.isEmpty()) {

            return;
        }
        final String dottedPath;

        if (pathPrefix.isEmpty()) {

            dottedPath = name;
        } else {

            dottedPath = pathPrefix + '.' + name;
        }

        if (seenPaths.add(dottedPath)) {

            registerByShape(property, rootType, sink, seenPaths, dottedPath, insideCollection);
        }
    }

    private void registerByShape(
        final SourceProperty property, final SourceType rootType, final List<QueryableProperty> sink,
        final Set<String> seenPaths, final String dottedPath, final boolean insideCollection) {

        final SourceTypeRef typeRef = property.type();
        final Optional<SourceType> targetEntity = SourceEntityTypeDetector.resolveEntityType(typeRef, extensions);

        if (targetEntity.isPresent()) {

            if (!insideCollection) {

                registerRelationship(property, targetEntity.get(), rootType, sink, seenPaths, dottedPath);
            }
            return;
        }

        if (SourceRelationshipTypes.isCollection(typeRef)) {

            if (!insideCollection) {

                registerCollection(property, rootType, sink, seenPaths, dottedPath);
            }
            return;
        }
        final Optional<SourceType> embeddable = SourceEmbeddableTypeDetector.resolve(typeRef, extensions);

        if (embeddable.isPresent()) {

            walk(embeddable.get(), rootType, sink, seenPaths, dottedPath, insideCollection);
            return;
        }
        sink.add(scalarLeaf(property, dottedPath, insideCollection));
    }

    private void registerRelationship(
        final SourceProperty property, final SourceType targetEntity, final SourceType rootType,
        final List<QueryableProperty> sink, final Set<String> seenPaths, final String dottedPath) {

        if (SourceFilterDirectives.traversable(property) && !isRootType(targetEntity, rootType)) {

            walk(targetEntity, rootType, sink, seenPaths, dottedPath, false);
            return;
        }

        if (SourceFilterDirectives.exposesFinders(property) || SourceFilterDirectives.filtered(property)) {

            final String idPath = dottedPath + '.' + ID_PROPERTY;

            if (seenPaths.add(idPath)) {

                sink.add(new QueryableProperty(idPath, SourceTypeNameResolver.entityIdType(targetEntity), false,
                    PropertyOperatorCategoriser.IDENTITY_OPS, QueryableProperty.ShapeKind.SCALAR));
            }
        }
    }

    private void registerCollection(
        final SourceProperty property, final SourceType rootType, final List<QueryableProperty> sink,
        final Set<String> seenPaths, final String dottedPath) {

        final Optional<SourceTypeRef> elementRef = SourceRelationshipTypes.collectionElement(property.type());

        if (elementRef.isEmpty()) {

            return;
        }
        final SourceTypeRef element = elementRef.get();
        final boolean traversable = SourceFilterDirectives.traversable(property);
        final Optional<SourceType> targetEntity = SourceEntityTypeDetector.resolveEntityType(element, extensions);

        if (targetEntity.isPresent()) {

            addCardinalityMarker(sink, dottedPath);

            if (traversable && !isRootType(targetEntity.get(), rootType)) {

                walk(targetEntity.get(), rootType, sink, seenPaths, dottedPath, true);
            }
            return;
        }
        final Optional<SourceType> embeddable = SourceEmbeddableTypeDetector.resolve(element, extensions);

        if (embeddable.isPresent()) {

            addCardinalityMarker(sink, dottedPath);

            if (traversable) {

                walk(embeddable.get(), rootType, sink, seenPaths, dottedPath, true);
            }
            return;
        }
        sink.add(new QueryableProperty(dottedPath, element.typeName(), false,
            PropertyOperatorCategoriser.COLLECTION_BASIC_OPS, QueryableProperty.ShapeKind.COLLECTION_ATTRIBUTE));
    }

    private static boolean isRootType(final SourceType candidate, final SourceType rootType) {

        return candidate.qualifiedName().equals(rootType.qualifiedName());
    }

    private static void addCardinalityMarker(final List<QueryableProperty> sink, final String dottedPath) {

        sink.add(new QueryableProperty(dottedPath, TypeName.OBJECT, false,
            PropertyOperatorCategoriser.COLLECTION_CARDINALITY_OPS, QueryableProperty.ShapeKind.COLLECTION_ATTRIBUTE));
    }

    private static QueryableProperty scalarLeaf(
        final SourceProperty property, final String dottedPath, final boolean insideCollection) {

        final QueryableProperty.ShapeKind shape;

        if (insideCollection) {

            shape = QueryableProperty.ShapeKind.COLLECTION_ELEMENT;
        } else {

            shape = QueryableProperty.ShapeKind.SCALAR;
        }
        return new QueryableProperty(dottedPath, property.type().typeName(), property.isNullable(), operators(property),
            shape);
    }

    private static Set<String> operators(final SourceProperty property) {

        final List<String> overrides = SourceFilterDirectives.operatorOverrides(property);

        if (!overrides.isEmpty()) {

            return Collections.unmodifiableSet(new LinkedHashSet<>(overrides));
        }
        final Set<String> typeDriven = SourcePropertyOperatorCategoriser.categorise(property.type());

        if (!property.isNullable()) {

            return typeDriven;
        }
        final Set<String> combined
            = new LinkedHashSet<>(typeDriven.size() + PropertyOperatorCategoriser.NULLABILITY_OPS.size());
        combined.addAll(typeDriven);
        combined.addAll(PropertyOperatorCategoriser.NULLABILITY_OPS);
        return Collections.unmodifiableSet(combined);
    }
}
