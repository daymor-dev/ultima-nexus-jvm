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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;

import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

/**
 * Reads the state a Java interface or abstract class exposes through accessors.
 *
 * <p>
 * A Java interface holds no fields, so its state is only visible as
 * {@code getX()} / {@code isX()} methods, inherited ones included. Kotlin needs
 * no equivalent — an interface there declares {@code val} properties the
 * property reader already sees — so this translation is what lets both
 * languages answer {@link dev.daymor.ultimanexus.jvm.processor.source.SourceType#properties()}
 * with the same meaning.
 * </p>
 *
 * {@snippet :
 *
 * List<SourceProperty> properties = JavacAccessorReader.read(typeElement, SourceShape.INTERFACE);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class JavacAccessorReader {

    /** Method names inherited from {@code Object} that carry no state. */
    private static final Set<String> OBJECT_METHODS
        = Set.of("getClass", "hashCode", "equals", "toString", "notify", "notifyAll", "wait", "clone", "finalize");

    /** The {@code get} prefix length. */
    private static final int GET_PREFIX_LENGTH = 3;

    /** The {@code is} prefix length. */
    private static final int IS_PREFIX_LENGTH = 2;

    /** The property-name start index after {@code get}. */
    private static final int GET_PROPERTY_START = 4;

    private JavacAccessorReader() {

        // Not instantiable
    }

    /**
     * Reads the accessor-backed state of a type, inherited members included.
     *
     * <p>
     * A name is kept only once: the most-derived declaration wins, so an
     * override does not produce a duplicate property.
     * </p>
     *
     * @param  typeElement the declaring type
     * @param  shape       the declaring type's shape
     * @return             the properties, in declaration order
     */
    static List<SourceProperty> read(final TypeElement typeElement, final SourceShape shape) {

        final Map<String,
            SourceProperty> byName = allMethods(typeElement).stream()
                .filter(ExecutableElement.class::isInstance)
                .map(ExecutableElement.class::cast)
                .filter(method -> !skip(method, shape))
                .flatMap(method -> Stream.ofNullable(toFieldName(method.getSimpleName().toString()))
                    .map(fieldName -> new JavacSourceProperty(method, method.getReturnType(), fieldName)))
                .collect(Collectors.toMap(SourceProperty::simpleName, property -> property, (first, next) -> first,
                    LinkedHashMap::new));

        return List.copyOf(byName.values());
    }

    private static List<Element> allMethods(final TypeElement typeElement) {

        final List<Element> methods = new ArrayList<>(typeElement.getEnclosedElements());

        for (final TypeMirror iface: typeElement.getInterfaces()) {

            if (iface instanceof final DeclaredType declaredType
                && declaredType.asElement() instanceof final TypeElement parent) {

                methods.addAll(allMethods(parent));
            }
        }

        if (typeElement.getSuperclass() instanceof final DeclaredType declaredType
            && declaredType.asElement() instanceof final TypeElement superType
            && !Object.class.getCanonicalName().equals(superType.getQualifiedName().toString())) {

            methods.addAll(allMethods(superType));
        }
        return methods;
    }

    private static boolean skip(final ExecutableElement method, final SourceShape shape) {

        final Set<Modifier> modifiers = method.getModifiers();

        if (method.getKind() != ElementKind.METHOD
            || modifiers.contains(Modifier.STATIC)
            || modifiers.contains(Modifier.DEFAULT)
            || !method.getParameters().isEmpty()) {

            return true;
        }

        if (shape == SourceShape.ABSTRACT_CLASS && !modifiers.contains(Modifier.ABSTRACT)) {

            return true;
        }
        return OBJECT_METHODS.contains(method.getSimpleName().toString())
            || method.getReturnType().getKind() == TypeKind.VOID;
    }

    private static String toFieldName(final String methodName) {

        if (methodName.startsWith("get")
            && methodName.length() > GET_PREFIX_LENGTH
            && Character.isUpperCase(methodName.charAt(GET_PREFIX_LENGTH))) {

            return Character.toLowerCase(methodName.charAt(GET_PREFIX_LENGTH))
                + methodName.substring(GET_PROPERTY_START);
        }

        if (methodName.startsWith("is")
            && methodName.length() > IS_PREFIX_LENGTH
            && Character.isUpperCase(methodName.charAt(IS_PREFIX_LENGTH))) {

            return Character.toLowerCase(methodName.charAt(IS_PREFIX_LENGTH)) + methodName.substring(GET_PREFIX_LENGTH);
        }
        return null;
    }
}
