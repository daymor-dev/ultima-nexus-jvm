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

package dev.daymor.ultimanexus.jvm.processor.source.javac;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;

import javax.lang.model.element.Element;
import javax.lang.model.element.Modifier;
import javax.lang.model.type.TypeMirror;

import com.squareup.javapoet.AnnotationSpec;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceTypeRef;

/**
 * {@link SourceProperty} backed by a Java record component, field, or accessor.
 *
 * <p>
 * Nullability is read from the {@code @Nullable} annotation, which is how Java
 * expresses it; the Kotlin backend answers the same question from the type's
 * own nullability marker.
 * </p>
 *
 * <p>
 * Both the declaring element and its type are inspected for that annotation,
 * because a {@code TYPE_USE} annotation such as jspecify's attaches to the type
 * rather than the element. On an accessor, {@code @Nullable String getName()}
 * therefore leaves the method element unannotated and marks the return type
 * instead, so reading only the element would report the property non-null.
 * </p>
 *
 * {@snippet :
 *
 * SourceProperty property = new JavacSourceProperty(component, component.asType(), "code");
 *
 * boolean optional = property.isNullable();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class JavacSourceProperty implements SourceProperty {

    /** Recognised {@code @Nullable} annotation simple name. */
    private static final String NULLABLE_SIMPLE_NAME = "Nullable";

    /** The declaring element (component, field, or accessor). */
    private final Element element;

    /** The property's declared type. */
    private final TypeMirror declaredType;

    /** The property name, already normalised from any accessor name. */
    private final String name;

    /**
     * Wraps a property-carrying element.
     *
     * @param element      the declaring element
     * @param declaredType the property's declared type
     * @param name         the normalised property name
     */
    public JavacSourceProperty(final Element element, final TypeMirror declaredType, final String name) {

        this.element = element;
        this.declaredType = declaredType;
        this.name = name;
    }

    /**
     * Returns the wrapped element, for callers still bridging to the Java
     * element model during the migration to this contract.
     *
     * @return the wrapped declaring element
     */
    public Element declaringElement() {

        return element;
    }

    @Override
    public String simpleName() {

        return name;
    }

    @Override
    public List<SourceAnnotation> annotations() {

        return JavacAnnotationLookup.declared(element);
    }

    @Override
    public Optional<SourceAnnotation> annotation(final String qualifiedName) {

        return JavacAnnotationLookup.find(element, qualifiedName);
    }

    @Override
    public List<AnnotationSpec> annotationSpecs(final Predicate<String> propagated) {

        return JavacAnnotationSpecs.copy(element, propagated);
    }

    @Override
    public SourceTypeRef type() {

        return new JavacSourceTypeRef(declaredType);
    }

    @Override
    public boolean isNullable() {

        return Stream
            .concat(annotations().stream().map(SourceAnnotation::qualifiedName),
                declaredType.getAnnotationMirrors().stream().map(mirror -> mirror.getAnnotationType().toString()))
            .anyMatch(JavacSourceProperty::isNullableAnnotation);
    }

    @Override
    public boolean isTransient() {

        return element.getModifiers().contains(Modifier.TRANSIENT);
    }

    private static boolean isNullableAnnotation(final String qualifiedName) {

        final int lastDot = qualifiedName.lastIndexOf('.');

        if (lastDot < 0) {

            return NULLABLE_SIMPLE_NAME.equals(qualifiedName);
        }
        return NULLABLE_SIMPLE_NAME.equals(qualifiedName.substring(lastDot + 1));
    }
}
