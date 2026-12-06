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
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;
import dev.daymor.ultimanexus.jvm.processor.common.extract.SourcePropertyReader;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reads annotation attributes off a language-neutral declaration.
 *
 * <p>
 * Every reader here takes a {@code SourceType} rather than a compiler element,
 * so a declaration written in either input language is read the same way. The
 * fallbacks matter as much as the values: an attribute the author omitted has
 * to resolve to the same default whichever compiler front end is running.
 * </p>
 *
 * {@snippet :
 *
 * String path = SourceAttributeReader.readStringAttribute(type, CRUD_FQN, "path");
 * }
 *
 * @author Malcolm Rozé
 * @see    SourceType
 * @since  0.9.0
 */
public final class SourceAttributeReader {

    /** Suffix of the embeddable type generated for an auto-embeddable property. */
    private static final String EMBEDDABLE_SUFFIX = "Embeddable";

    /**
     * The type names a {@code Class}-valued attribute carries when the author
     * left it at its default.
     *
     * <p>
     * The sentinel has two spellings because each compiler front end reports
     * the unset default in its own vocabulary, so a reader accepting only one
     * of them treats an omitted attribute as a real value on the other.
     * </p>
     */
    private static final Set<String> UNSET_CLASS_SENTINELS = Set.of("void", "java.lang.Void", "kotlin.Unit");

    private SourceAttributeReader() {

        // Not instantiable
    }

    /**
     * Returns whether a language-neutral declaration carries the annotation.
     *
     * @param  type          the declaration to inspect
     * @param  annotationFqn the fully qualified annotation name
     * @return               {@code true} when the annotation is present
     */
    public static boolean hasAnnotation(final SourceType type, final String annotationFqn) {

        return type.annotation(annotationFqn).isPresent();
    }

    /**
     * Reads a CRUD-operation attribute from a language-neutral declaration.
     *
     * @param  type          the annotated declaration
     * @param  annotationFqn the fully qualified annotation name
     * @param  attributeName the attribute name
     * @return               the declared operations, all of them when the
     *                       annotation or attribute is absent
     */
    public static
        CrudOperationSet readOperations(final SourceType type, final String annotationFqn, final String attributeName) {

        final Optional<SourceAnnotation> annotation = type.annotation(annotationFqn);

        if (annotation.isEmpty()) {

            return CrudOperationSet.all();
        }
        final List<String> declared = annotation.get().enumArrayValue(attributeName);

        if (declared.isEmpty()) {

            return CrudOperationSet.all();
        }
        return CrudOperationSet.of(declared.toArray(String[]::new));
    }

    /**
     * Reads a {@code Class}-valued annotation attribute from a
     * language-neutral declaration.
     *
     * <p>
     * An attribute the author left at its default resolves to empty rather
     * than to the sentinel type the compiler reports for it.
     * </p>
     *
     * @param  type          the annotated declaration
     * @param  annotationFqn the fully qualified annotation name
     * @param  attributeName the attribute name
     * @return               the referenced type's qualified name, empty when
     *                       absent or left at its default
     */
    public static
        String readClassAttribute(final SourceType type, final String annotationFqn, final String attributeName) {

        return type.annotation(annotationFqn)
            .flatMap(annotation -> annotation.classValue(attributeName))
            .filter(qualifiedName -> !UNSET_CLASS_SENTINELS.contains(qualifiedName))
            .orElse("");
    }

    /**
     * Reads a string annotation attribute from a language-neutral
     * declaration.
     *
     * @param  type          the annotated declaration
     * @param  annotationFqn the fully qualified annotation name
     * @param  attributeName the attribute name
     * @return               the attribute value, empty when absent
     */
    public static
        String readStringAttribute(final SourceType type, final String annotationFqn, final String attributeName) {

        return type.annotation(annotationFqn).flatMap(annotation -> annotation.stringValue(attributeName)).orElse("");
    }

    /**
     * Reads an {@code enum} annotation attribute from a language-neutral
     * declaration.
     *
     * @param  type          the annotated declaration
     * @param  annotationFqn the fully qualified annotation name
     * @param  attributeName the attribute name
     * @return               the enum constant's simple name, empty when absent
     */
    public static
        String readEnumAttribute(final SourceType type, final String annotationFqn, final String attributeName) {

        return type.annotation(annotationFqn).flatMap(annotation -> annotation.enumValue(attributeName)).orElse("");
    }

    /**
     * Reads a {@code boolean} annotation attribute from a language-neutral
     * declaration.
     *
     * @param  type          the annotated declaration
     * @param  annotationFqn the fully qualified annotation name
     * @param  attributeName the attribute name
     * @return               the attribute value, {@code false} when absent
     */
    public static
        boolean readBooleanAttribute(final SourceType type, final String annotationFqn, final String attributeName) {

        return type.annotation(annotationFqn)
            .flatMap(annotation -> annotation.booleanValue(attributeName))
            .orElse(false);
    }

    /**
     * Reads an {@code int} annotation attribute from a language-neutral
     * declaration.
     *
     * @param  type          the annotated declaration
     * @param  annotationFqn the fully qualified annotation name
     * @param  attributeName the attribute name
     * @param  defaultValue  the value returned when the attribute is absent
     * @return               the attribute value, or the default
     */
    public static int readIntAttribute(
        final SourceType type, final String annotationFqn, final String attributeName, final int defaultValue) {

        return type.annotation(annotationFqn)
            .flatMap(annotation -> annotation.intValue(attributeName))
            .orElse(defaultValue);
    }

    /**
     * Resolves the auto-embeddable types a declaration's properties refer to,
     * independently of the input language.
     *
     * @param  properties       the owner's resolved properties
     * @param  targetPackage    the package the generated embeddables land in
     * @param  excludedPackages annotation package prefixes not propagated
     * @param  environment      the host compiler services
     * @param  extensions       the SPI extension registry
     * @return                  one entry per distinct auto-embeddable type
     */
    public static List<EmbeddableTypeInfo> resolveAutoEmbeddables(
        final List<PropertyDescriptor> properties, final String targetPackage, final Set<String> excludedPackages,
        final SourceEnvironment environment, final EntityGenerationExtensions extensions) {

        final List<EmbeddableTypeInfo> result = new ArrayList<>();
        final Set<String> seen = new HashSet<>();

        for (final PropertyDescriptor property: properties) {

            if (!property.isAutoEmbeddable() || !(property.type() instanceof final ClassName sourceClassName)) {

                continue;
            }
            final String qualifiedName = sourceClassName.canonicalName();

            if (!seen.add(qualifiedName)) {

                continue;
            }
            final SourceType sourceType = environment.findType(qualifiedName).orElse(null);

            if (sourceType == null) {

                continue;
            }
            final List<PropertyDescriptor> embeddableProps
                = SourcePropertyReader.read(sourceType, "", Set.of(), excludedPackages, extensions);
            final ClassName generatedName
                = ClassName.get(targetPackage, sourceClassName.simpleName() + EMBEDDABLE_SUFFIX);

            result.add(new EmbeddableTypeInfo(generatedName, sourceClassName, embeddableProps, List.of(), false,
                List.of(), property.fieldName(), GetterNames.OwnerShape.BEAN));
        }
        return List.copyOf(result);
    }
}
