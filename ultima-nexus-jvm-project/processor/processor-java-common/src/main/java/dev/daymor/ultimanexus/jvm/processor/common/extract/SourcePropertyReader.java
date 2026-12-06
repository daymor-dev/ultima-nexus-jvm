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

package dev.daymor.ultimanexus.jvm.processor.common.extract;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.squareup.javapoet.AnnotationSpec;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceTypeRef;

/**
 * Extracts {@link PropertyDescriptor} instances from a language-neutral type.
 *
 * <p>
 * The three shapes Java distinguishes — record components, instance fields, and
 * accessors — are already reconciled by the source model, so this reader sees
 * one uniform list of properties whichever language declared them.
 * </p>
 *
 * {@snippet :
 *
 * List<PropertyDescriptor> properties
 *     = SourcePropertyReader.read(sourceType, Set.of("id"), Set.of("lombok"), extensions);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SourcePropertyReader {

    /**
     * The annotation that must survive package exclusion because the
     * {@code toString} builder reads its strategy from the propagated spec. Its
     * {@code SOURCE} retention keeps it out of the generated class file.
     */
    private static final String MASKED_FQN = "dev.daymor.ultimanexus.jvm.annotation.Masked";

    private SourcePropertyReader() {

        // Not instantiable
    }

    /**
     * Reads the descriptors of every property the type declares.
     *
     * @param  sourceType         the type to inspect
     * @param  excludedFieldNames property names to skip
     * @param  excludedPackages   annotation package prefixes not propagated
     * @param  extensions         the registered persistence extensions
     * @return                    the descriptors, in declaration order
     */
    public static List<PropertyDescriptor> read(
        final SourceType sourceType, final Set<String> excludedFieldNames, final Set<String> excludedPackages,
        final EntityGenerationExtensions extensions) {

        return sourceType.properties()
            .stream()
            .filter(property -> !excludedFieldNames.contains(property.simpleName()))
            .map(property -> describe(property, sourceType, excludedPackages, extensions))
            .toList();
    }

    /**
     * Reads the descriptors of every property the type declares, skipping the
     * state a named interface contributes.
     *
     * <p>
     * The identity interface a generated entity implements declares the id
     * accessor, which the entity carries as its own key rather than as an
     * ordinary property. Naming that interface here keeps its members out
     * whatever the type's shape.
     * </p>
     *
     * @param  sourceType         the type to inspect
     * @param  excludedInterface  the qualified name of an interface whose state
     *                            is not this type's own, or empty for none
     * @param  excludedFieldNames property names to skip
     * @param  excludedPackages   annotation package prefixes not propagated
     * @param  extensions         the registered persistence extensions
     * @return                    the descriptors, in declaration order
     */
    public static List<PropertyDescriptor> read(
        final SourceType sourceType, final String excludedInterface, final Set<String> excludedFieldNames,
        final Set<String> excludedPackages, final EntityGenerationExtensions extensions) {

        final Set<String> skipped = new HashSet<>(excludedFieldNames);
        namesDeclaredBy(sourceType, excludedInterface, skipped);
        return read(sourceType, skipped, excludedPackages, extensions);
    }

    private static
        void namesDeclaredBy(final SourceType sourceType, final String excludedInterface, final Set<String> skipped) {

        if (excludedInterface.isEmpty()) {

            return;
        }

        for (final SourceTypeRef implemented: sourceType.interfaces()) {

            final Optional<SourceType> declaration = implemented.declaration();

            if (excludedInterface.equals(implemented.qualifiedName())) {

                declaration.map(SourceType::properties)
                    .orElseGet(List::of)
                    .forEach(property -> skipped.add(property.simpleName()));
            } else {

                declaration.ifPresent(type -> namesDeclaredBy(type, excludedInterface, skipped));
            }
        }
    }

    private static PropertyDescriptor describe(
        final SourceProperty property, final SourceType owner, final Set<String> excludedPackages,
        final EntityGenerationExtensions extensions) {

        final boolean enumType = SourcePropertyAnalyzer.isEnumType(property);
        final boolean embeddable = SourcePropertyAnalyzer.isEmbeddableType(property, extensions);
        final boolean autoEmbeddable = !embeddable
            && !enumType
            && !property.isTransient()
            && SourcePropertyAnalyzer.isAutoEmbeddableType(property, extensions);
        RelationshipDescriptor relationship = null;

        if (!autoEmbeddable && !embeddable) {

            relationship = SourceRelationshipInferenceEngine.detect(property, owner, extensions);
        }

        return new PropertyDescriptor(property.simpleName(), property.type().typeName(),
            propagatedAnnotations(property, excludedPackages), enumType, embeddable, autoEmbeddable, relationship);
    }

    private static
        List<AnnotationSpec> propagatedAnnotations(final SourceProperty property, final Set<String> excludedPackages) {

        return property.annotationSpecs(qualifiedName -> MASKED_FQN.equals(qualifiedName)
            || excludedPackages.stream().noneMatch(qualifiedName::startsWith));
    }
}
