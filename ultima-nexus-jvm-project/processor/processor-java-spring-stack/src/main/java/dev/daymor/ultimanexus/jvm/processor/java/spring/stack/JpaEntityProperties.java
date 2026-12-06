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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;

/**
 * Maps the entity's neutral properties into the shapes the JPA entity
 * generator emits.
 *
 * <p>
 * A source property and its persisted counterpart differ in three ways the
 * generator cannot infer: a non-null source property becomes a nullable
 * entity field (the row is built before it is populated), an auto-embeddable
 * property is retyped to the generated embeddable class, and a relationship
 * is retyped to the target entity — wrapped in a {@code Set} when it is a
 * collection, which is what keeps a multi-bag fetch from producing a
 * cartesian product. Its declared constraints are kept, so an entity that
 * is also the request body validates the field as the source declares it.
 * </p>
 *
 * {@snippet :
 *
 * List<PropertyDescriptor> entityProperties = JpaEntityProperties.map(metadata);
 * }
 *
 * @author Malcolm Rozé
 * @see    EntityClassEmitter
 * @since  0.9.0
 */
final class JpaEntityProperties {

    private JpaEntityProperties() {

        // Not instantiable
    }

    /**
     * Maps every property of the entity into its persisted shape.
     *
     * @param  metadata           the entity metadata.
     * @param  nullableAnnotation the annotation applied to a field the row
     *                            may not have populated yet.
     * @return                    the properties the JPA generator emits.
     */
    static List<PropertyDescriptor> map(final EntityMetadata metadata, final List<AnnotationSpec> nullableAnnotation) {

        final Map<ClassName, EmbeddableTypeInfo> typeMap = buildEmbeddableTypeMap(metadata);
        final boolean softDelete = metadata.softDelete();
        return metadata.properties()
            .stream()
            .map(p -> toEntityProperty(p, nullableAnnotation, typeMap, softDelete))
            .toList();
    }

    private static Map<ClassName, EmbeddableTypeInfo> buildEmbeddableTypeMap(final EntityMetadata metadata) {

        final Map<ClassName, EmbeddableTypeInfo> map = new HashMap<>();

        for (final EmbeddableTypeInfo info: metadata.embeddableTypes()) {

            map.put(info.sourceTypeName(), info);
        }
        return map;
    }

    private static PropertyDescriptor toEntityProperty(
        final PropertyDescriptor property, final List<AnnotationSpec> nullableAnnotation,
        final Map<ClassName, EmbeddableTypeInfo> typeMap, final boolean softDelete) {

        final List<AnnotationSpec> annotations;

        if (property.isNullable()) {

            annotations = property.annotations();
        } else {

            annotations = withNullable(property.annotations(), nullableAnnotation);
        }

        if (property.isAutoEmbeddable() && property.type() instanceof final ClassName sourceType) {

            final EmbeddableTypeInfo info = typeMap.get(sourceType);

            if (info != null) {

                return new PropertyDescriptor(property.fieldName(), info.generatedClassName(), annotations, false, true,
                    false, null);
            }
        }

        if (property.isRelationship()) {

            return toRelationshipProperty(property, annotations, softDelete);
        }
        return new PropertyDescriptor(property.fieldName(), property.type(), annotations, property.isEnum(),
            property.isEmbeddable(), property.isAutoEmbeddable(), property.relationship());
    }

    // The field is nullable only because the row exists before it is populated; the property's own
    // constraints still describe every value it may hold, and where the entity is itself the request
    // body they are the only validation the field gets.
    private static List<AnnotationSpec> withNullable(
        final List<AnnotationSpec> declared, final List<AnnotationSpec> nullableAnnotation) {

        final List<AnnotationSpec> annotations = new ArrayList<>(nullableAnnotation.size() + declared.size());
        annotations.addAll(nullableAnnotation);
        annotations.addAll(declared);
        return annotations;
    }

    private static PropertyDescriptor toRelationshipProperty(
        final PropertyDescriptor property, final List<AnnotationSpec> annotations, final boolean targetSoftDelete) {

        final RelationshipDescriptor rel = property.relationship();
        assert rel != null;
        TypeName entityType = rel.targetEntityType();

        if (rel.isCollection()) {

            entityType = ParameterizedTypeName.get(ClassName.get(Set.class), entityType);
        }
        final RelationshipDescriptor resolved = new RelationshipDescriptor(rel.kind(),
            new RelationshipMapping(rel.bidirectional(), rel.mappedBy(), rel.inverseFieldName(), targetSoftDelete,
                rel.mapping().targetVersioned(), rel.mapping().versionedReach(), rel.mapping().targetFilterable()),
            rel.persistence(), rel.codegen(), rel.targetAccess());
        return new PropertyDescriptor(property.fieldName(), entityType, annotations, false, false, false, resolved);
    }
}
