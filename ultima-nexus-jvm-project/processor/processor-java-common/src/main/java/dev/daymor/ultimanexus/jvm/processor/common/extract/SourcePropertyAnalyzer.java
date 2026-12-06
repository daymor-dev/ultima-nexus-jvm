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

import java.util.Optional;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceTriggerBundles;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Classifies a property's type as an enum, an embeddable, or an entity,
 * independently of the language the property was declared in.
 *
 * <p>
 * Only framework-owned markers are known here; vendor markers such as
 * {@code jakarta.persistence.Embeddable} arrive through the registered
 * persistence extensions, which keeps this class free of any one backend.
 * </p>
 *
 * {@snippet :
 *
 * boolean embeddable = SourcePropertyAnalyzer.isEmbeddableType(property, extensions);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SourcePropertyAnalyzer {

    /** JDK package prefixes whose types are never embeddable. */
    private static final Set<String> JDK_PACKAGES = Set.of("java.lang", "java.util", "java.time", "java.math");

    /**
     * Framework-owned type-level annotations that always designate an entity,
     * whatever extensions are registered.
     */
    private static final Set<String> FRAMEWORK_ENTITY_ANNOTATIONS = Set.of(
        "dev.daymor.ultimanexus.jvm.annotation.GenerateEntity", "dev.daymor.ultimanexus.jvm.annotation.GenerateStack",
        "dev.daymor.ultimanexus.jvm.annotation.GenerateApplication");

    private SourcePropertyAnalyzer() {

        // Not instantiable
    }

    /**
     * Reports whether the property's type is an enum.
     *
     * @param  property the property to classify
     * @return          {@code true} when the type is an enum
     */
    static boolean isEnumType(final SourceProperty property) {

        return property.type().declaration().filter(type -> type.shape() == SourceShape.ENUM).isPresent();
    }

    /**
     * Reports whether an extension recognises the property's type as an
     * embeddable value type.
     *
     * @param  property   the property to classify
     * @param  extensions the registered persistence extensions
     * @return            {@code true} when the type is an embeddable
     */
    static boolean isEmbeddableType(final SourceProperty property, final EntityGenerationExtensions extensions) {

        return property.type()
            .declaration()
            .filter(type -> extensions.anyMatch(extension -> extension.isEmbeddableType(type)))
            .isPresent();
    }

    /**
     * Reports whether the property's type should be treated as an embeddable
     * even though nothing marked it as one.
     *
     * @param  property   the property to classify
     * @param  extensions the registered persistence extensions
     * @return            {@code true} when the type is an implicit embeddable
     */
    static boolean isAutoEmbeddableType(final SourceProperty property, final EntityGenerationExtensions extensions) {

        final Optional<SourceType> declaration = property.type().declaration();

        if (declaration.isEmpty()) {

            return false;
        }
        final SourceType type = declaration.get();

        return !isJdkType(type) && !isEntityType(type, extensions) && !anyExtensionSuppresses(property, extensions);
    }

    /**
     * Reports whether the type is an entity, either by a framework marker, an
     * extension, or by being nested inside an annotated entity.
     *
     * @param  type       the type to classify
     * @param  extensions the registered persistence extensions
     * @return            {@code true} when the type is an entity
     */
    static boolean isEntityType(final SourceType type, final EntityGenerationExtensions extensions) {

        if (type.shape() == SourceShape.ENUM) {

            return false;
        }

        if (hasFrameworkEntityAnnotation(type) || extensions.anyMatch(extension -> extension.isEntityType(type))) {

            return true;
        }
        return type.enclosingType().filter(SourcePropertyAnalyzer::hasFrameworkEntityAnnotation).isPresent();
    }

    /**
     * Reports whether an extension claims one of the property's annotations
     * means it should not be auto-detected.
     *
     * @param  property   the property to inspect
     * @param  extensions the registered persistence extensions
     * @return            {@code true} when auto-detection is suppressed
     */
    static boolean anyExtensionSuppresses(final SourceProperty property, final EntityGenerationExtensions extensions) {

        return property.annotations()
            .stream()
            .anyMatch(annotation -> extensions.anyMatch(extension -> extension.suppressesAutoDetection(annotation)));
    }

    /**
     * Reports whether the qualified name is a framework-owned generator
     * annotation.
     *
     * @param  qualifiedName the annotation's fully qualified name
     * @return               {@code true} when the annotation designates an
     *                       entity
     */
    static boolean isFrameworkEntityAnnotation(final String qualifiedName) {

        return FRAMEWORK_ENTITY_ANNOTATIONS.contains(qualifiedName);
    }

    // A trigger carried by a bundling annotation counts as if it were written directly, so a field
    // typed by a @CrudApi record is the relationship a @GenerateStack one would be.
    private static boolean hasFrameworkEntityAnnotation(final SourceType type) {

        return FRAMEWORK_ENTITY_ANNOTATIONS.stream().anyMatch(trigger -> SourceTriggerBundles.carries(type, trigger));
    }

    private static boolean isJdkType(final SourceType type) {

        final String qualifiedName = type.qualifiedName();

        return JDK_PACKAGES.stream().anyMatch(qualifiedName::startsWith);
    }
}
