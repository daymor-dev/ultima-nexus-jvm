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
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves {@code @ValueObject} annotations on a language-neutral type,
 * grouping scalar fields into embeddable value objects.
 *
 * <p>
 * Type-level {@code @ValueObject} annotations provide group configuration
 * (class name, field annotations, class annotations). Field-level
 * {@code @ValueObject("groupName")} annotations assign fields to groups. The
 * resolver rewrites the property list by removing grouped fields and adding a
 * single embedded property per group.
 * </p>
 *
 * <p>
 * A group name is taken from {@code className} when written and from
 * {@code value} otherwise, at both the type and the field level, so the two
 * spellings address the same group.
 * </p>
 *
 * {@snippet :
 *
 * ValueObjectResult result = SourceValueObjectResolver.resolve(sourceType, properties, "com.example");
 * }
 *
 * @author Malcolm Rozé
 * @see    ValueObjectResult
 * @since  0.9.0
 */
public final class SourceValueObjectResolver {

    /** The ValueObject annotation FQN. */
    private static final String VALUE_OBJECT_FQN = "dev.daymor.ultimanexus.jvm.annotation.ValueObject";

    /** The ValueObjects container annotation FQN. */
    private static final String VALUE_OBJECTS_FQN = "dev.daymor.ultimanexus.jvm.annotation.ValueObjects";

    /** The annotation member name "value". */
    private static final String VALUE_MEMBER = "value";

    /** The annotation member name "className". */
    private static final String CLASS_NAME_MEMBER = "className";

    /** The member listing annotations copied onto the embedded field. */
    private static final String FIELD_ANNOTATIONS_MEMBER = "fieldAnnotations";

    /** The member listing annotations copied onto the generated class. */
    private static final String CLASS_ANNOTATIONS_MEMBER = "classAnnotations";

    private SourceValueObjectResolver() {

        // Not instantiable
    }

    /**
     * Resolves {@code @ValueObject} annotations and produces a rewritten
     * property list with embeddable type infos.
     *
     * @param  type          the annotated type
     * @param  properties    the original property descriptors
     * @param  targetPackage the package for generated classes
     * @return               the resolution result, or {@code null} when the
     *                       type declares no field-level
     *                       {@code @ValueObject}
     */
    public static @Nullable ValueObjectResult resolve(
        final SourceType type, final List<PropertyDescriptor> properties, final String targetPackage) {

        final Map<String, GroupConfig> typeLevelConfigs = readTypeLevelConfigs(type);
        final Map<String, List<PropertyDescriptor>> fieldGroups = groupFieldsByAnnotation(type, properties);

        if (fieldGroups.isEmpty()) {

            return null;
        }
        final List<PropertyDescriptor> rewritten = new ArrayList<>();
        final List<EmbeddableTypeInfo> embeddableTypes = new ArrayList<>();
        final Set<String> groupedFieldNames = collectGroupedFieldNames(fieldGroups);

        for (final PropertyDescriptor property: properties) {

            if (!groupedFieldNames.contains(property.fieldName())) {

                rewritten.add(property);
            }
        }

        for (final Map.Entry<String, List<PropertyDescriptor>> entry: fieldGroups.entrySet()) {

            final GroupConfig config = typeLevelConfigs.getOrDefault(entry.getKey(), GroupConfig.EMPTY);
            final String resolvedClassName = resolveClassName(entry.getKey(), config);
            final ClassName generatedName = ClassName.get(targetPackage, resolvedClassName);
            final String embeddedFieldName = NamingConventions.decapitalize(resolvedClassName);
            final List<String> sourceFieldNames = entry.getValue().stream().map(PropertyDescriptor::fieldName).toList();

            embeddableTypes
                .add(new EmbeddableTypeInfo(generatedName, generatedName, buildEmbeddableProperties(entry.getValue()),
                    config.classAnnotations(), true, sourceFieldNames, embeddedFieldName, GetterNames.OwnerShape.BEAN));
            rewritten.add(new PropertyDescriptor(embeddedFieldName, generatedName, config.fieldAnnotations(), false,
                true, false, null));
        }
        return new ValueObjectResult(rewritten, embeddableTypes);
    }

    private static Map<String, GroupConfig> readTypeLevelConfigs(final SourceType type) {

        final Map<String, GroupConfig> configs = new LinkedHashMap<>();

        for (final SourceAnnotation annotation: type.composedAnnotations()) {

            if (VALUE_OBJECT_FQN.equals(annotation.qualifiedName())) {

                addTypeLevelConfig(annotation, configs);
            } else if (VALUE_OBJECTS_FQN.equals(annotation.qualifiedName())) {

                for (final SourceAnnotation nested: annotation.annotationArrayValue(VALUE_MEMBER)) {

                    addTypeLevelConfig(nested, configs);
                }
            }
        }
        return configs;
    }

    private static void addTypeLevelConfig(final SourceAnnotation annotation, final Map<String, GroupConfig> configs) {

        final String className = annotation.stringValue(CLASS_NAME_MEMBER).orElse("");
        final String groupName = declaredGroupName(annotation);

        if (!groupName.isEmpty()) {

            configs.put(groupName, new GroupConfig(className, annotationSpecs(annotation, FIELD_ANNOTATIONS_MEMBER),
                annotationSpecs(annotation, CLASS_ANNOTATIONS_MEMBER)));
        }
    }

    @SuppressWarnings("PMD.AvoidInstantiatingObjectsInLoops")
    private static Map<String, List<PropertyDescriptor>> groupFieldsByAnnotation(
        final SourceType type, final List<PropertyDescriptor> properties) {

        final Map<String, List<PropertyDescriptor>> groups = new LinkedHashMap<>();

        for (final SourceProperty component: type.properties()) {

            final String groupName = readFieldLevelGroupName(component);

            if (groupName == null) {

                continue;
            }
            final PropertyDescriptor property = findProperty(properties, component.simpleName());

            if (property != null) {

                groups.computeIfAbsent(groupName, key -> new ArrayList<>()).add(property);
            }
        }
        return groups;
    }

    private static @Nullable String readFieldLevelGroupName(final SourceProperty component) {

        return component.annotation(VALUE_OBJECT_FQN)
            .map(SourceValueObjectResolver::declaredGroupName)
            .filter(name -> !name.isEmpty())
            .orElse(null);
    }

    private static String declaredGroupName(final SourceAnnotation annotation) {

        final String className = annotation.stringValue(CLASS_NAME_MEMBER).orElse("");

        if (className.isEmpty()) {

            return annotation.stringValue(VALUE_MEMBER).orElse("");
        }
        return className;
    }

    private static @Nullable
        PropertyDescriptor findProperty(final List<PropertyDescriptor> properties, final String fieldName) {

        for (final PropertyDescriptor property: properties) {

            if (property.fieldName().equals(fieldName)) {

                return property;
            }
        }
        return null;
    }

    private static Set<String> collectGroupedFieldNames(final Map<String, List<PropertyDescriptor>> fieldGroups) {

        final Set<String> names = new HashSet<>();

        for (final List<PropertyDescriptor> group: fieldGroups.values()) {

            for (final PropertyDescriptor property: group) {

                names.add(property.fieldName());
            }
        }
        return names;
    }

    private static List<PropertyDescriptor> buildEmbeddableProperties(final List<PropertyDescriptor> groupProps) {

        final List<PropertyDescriptor> result = new ArrayList<>();

        for (final PropertyDescriptor property: groupProps) {

            result.add(new PropertyDescriptor(property.fieldName(), property.type(), property.annotations(), false,
                false, false, null));
        }
        return result;
    }

    private static String resolveClassName(final String groupName, final GroupConfig config) {

        if (config.className().isEmpty()) {

            return NamingConventions.capitalize(groupName);
        }
        return NamingConventions.capitalize(config.className());
    }

    private static List<AnnotationSpec> annotationSpecs(final SourceAnnotation annotation, final String memberName) {

        final List<AnnotationSpec> result = new ArrayList<>();

        for (final String qualifiedName: annotation.classArrayValue(memberName)) {

            result.add(AnnotationSpec.builder(className(qualifiedName)).build());
        }
        return result;
    }

    private static ClassName className(final String qualifiedName) {

        final int lastDot = qualifiedName.lastIndexOf('.');

        if (lastDot < 0) {

            return ClassName.get("", qualifiedName);
        }
        return ClassName.get(qualifiedName.substring(0, lastDot), qualifiedName.substring(lastDot + 1));
    }

    /**
     * Type-level configuration for a value object group.
     *
     * @param className        the explicit class name override
     * @param fieldAnnotations annotations for the embedded field
     * @param classAnnotations annotations for the generated class
     */
    private record GroupConfig(
        String className, List<AnnotationSpec> fieldAnnotations, List<AnnotationSpec> classAnnotations) {

        /** Empty config with no overrides. */
        static final GroupConfig EMPTY = new GroupConfig("", List.of(), List.of());
    }
}
