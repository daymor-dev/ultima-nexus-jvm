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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.Name;
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.TypeParameterElement;
import javax.lang.model.type.NoType;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceMethod;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceTypeRef;

/**
 * {@link SourceType} backed by a Java {@link TypeElement}.
 *
 * <p>
 * Every accessor is a thin delegation to the wrapped element; the one piece of
 * real logic, reading the type's persistable members, lives in
 * {@link JavacPropertyReader}.
 * </p>
 *
 * {@snippet :
 *
 * SourceType type = new JavacSourceType(typeElement);
 *
 * List<SourceProperty> properties = type.properties();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
public final class JavacSourceType implements SourceType {

    /** The wrapped type element. */
    private final TypeElement wrapped;

    /**
     * Wraps a type element.
     *
     * @param typeElement the type to wrap
     */
    public JavacSourceType(final TypeElement typeElement) {

        this.wrapped = typeElement;
    }

    /**
     * Returns the wrapped element, for callers still bridging to the Java
     * element model during the migration to this contract.
     *
     * @return the wrapped type element
     */
    public TypeElement typeElement() {

        return wrapped;
    }

    /**
     * Wraps each type element, preserving iteration order.
     *
     * @param  typeElements the types to wrap
     * @return              the wrapped types, in the order given
     */
    public static List<SourceType> wrapAll(final Iterable<? extends TypeElement> typeElements) {

        final List<SourceType> wrappedTypes = new ArrayList<>();

        for (final TypeElement typeElement: typeElements) {

            wrappedTypes.add(new JavacSourceType(typeElement));
        }
        return Collections.unmodifiableList(wrappedTypes);
    }

    @Override
    public String simpleName() {

        final Name name = wrapped.getSimpleName();

        // javac leaves the name unset on a declaration it could not resolve — an unresolved
        // supertype, a type erased by an earlier error — and callers treat "no name" as
        // "nothing to register" rather than failing the round on top of the original error.
        if (name == null) {

            return "";
        }
        return name.toString();
    }

    @Override
    public String qualifiedName() {

        return wrapped.getQualifiedName().toString();
    }

    @Override
    public String packageName() {

        Element enclosing = wrapped.getEnclosingElement();

        while (enclosing != null) {

            if (enclosing instanceof final PackageElement packageElement) {

                return packageElement.getQualifiedName().toString();
            }
            enclosing = enclosing.getEnclosingElement();
        }
        return "";
    }

    @Override
    public ClassName className() {

        return ClassName.get(wrapped);
    }

    @Override
    public SourceShape shape() {

        final ElementKind kind = wrapped.getKind();
        final SourceShape resolved;

        if (kind == ElementKind.INTERFACE) {

            resolved = SourceShape.INTERFACE;
        } else if (kind == ElementKind.ENUM) {

            resolved = SourceShape.ENUM;
        } else if (wrapped.getModifiers().contains(Modifier.ABSTRACT)) {

            resolved = SourceShape.ABSTRACT_CLASS;
        } else if (kind == ElementKind.RECORD) {

            resolved = SourceShape.RECORD;
        } else {

            resolved = SourceShape.CONCRETE_CLASS;
        }
        return resolved;
    }

    @Override
    public List<SourceProperty> properties() {

        return JavacPropertyReader.read(wrapped, shape());
    }

    @Override
    public List<SourceMethod> methods() {

        final List<SourceMethod> methods = new ArrayList<>();

        for (final Element enclosed: wrapped.getEnclosedElements()) {

            if (enclosed instanceof final ExecutableElement method && enclosed.getKind() == ElementKind.METHOD) {

                methods.add(new JavacSourceMethod(method));
            }
        }
        return List.copyOf(methods);
    }

    @Override
    public List<SourceTypeRef> interfaces() {

        return wrapped.getInterfaces().stream().<SourceTypeRef>map(JavacSourceTypeRef::new).toList();
    }

    @Override
    public Optional<SourceTypeRef> superclass() {

        if (wrapped.getSuperclass() instanceof NoType) {

            return Optional.empty();
        }
        return Optional.of(new JavacSourceTypeRef(wrapped.getSuperclass()));
    }

    @Override
    public Optional<SourceType> enclosingType() {

        if (wrapped.getEnclosingElement() instanceof final TypeElement enclosing) {

            return Optional.of(new JavacSourceType(enclosing));
        }
        return Optional.empty();
    }

    @Override
    public List<SourceType> nestedTypes() {

        final List<SourceType> nested = new ArrayList<>();

        for (final Element enclosed: wrapped.getEnclosedElements()) {

            if (enclosed instanceof final TypeElement nestedType) {

                nested.add(new JavacSourceType(nestedType));
            }
        }
        return List.copyOf(nested);
    }

    @Override
    public List<String> typeParameterNames() {

        final List<String> names = new ArrayList<>();

        for (final TypeParameterElement parameter: wrapped.getTypeParameters()) {

            names.add(parameter.getSimpleName().toString());
        }
        return List.copyOf(names);
    }

    @Override
    public List<String> enumConstantNames() {

        final List<String> names = new ArrayList<>();

        for (final Element enclosed: wrapped.getEnclosedElements()) {

            if (enclosed.getKind() == ElementKind.ENUM_CONSTANT) {

                names.add(enclosed.getSimpleName().toString());
            }
        }
        return List.copyOf(names);
    }

    @Override
    public List<SourceAnnotation> annotations() {

        return JavacAnnotationLookup.declared(wrapped);
    }

    @Override
    public Optional<SourceAnnotation> annotation(final String qualifiedName) {

        return JavacAnnotationLookup.find(wrapped, qualifiedName);
    }

    @Override
    public List<AnnotationSpec> annotationSpecs(final Predicate<String> propagated) {

        return JavacAnnotationSpecs.copy(wrapped, propagated);
    }
}
