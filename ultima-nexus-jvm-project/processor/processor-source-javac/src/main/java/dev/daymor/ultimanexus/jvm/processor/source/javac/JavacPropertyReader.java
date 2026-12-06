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
import java.util.List;

import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.RecordComponentElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;

import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

/**
 * Reads the persistable members of a Java type element.
 *
 * <p>
 * Java expresses state three ways depending on the declaration: records as
 * components, classes as instance fields, and interfaces or abstract classes as
 * accessor methods. Dispatching between them here leaves the surrounding type
 * view a thin delegation over the neutral contract.
 * </p>
 *
 * {@snippet :
 *
 * List<SourceProperty> properties = JavacPropertyReader.read(typeElement, SourceShape.RECORD);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class JavacPropertyReader {

    private JavacPropertyReader() {

        // Not instantiable
    }

    /**
     * Reads the persistable members of a type, in declaration order.
     *
     * @param  typeElement the declaring type
     * @param  shape       the declaring type's shape
     * @return             the properties, in declaration order
     */
    static List<SourceProperty> read(final TypeElement typeElement, final SourceShape shape) {

        if (typeElement.getKind() == ElementKind.RECORD) {

            return recordComponents(typeElement);
        }

        if (shape == SourceShape.INTERFACE || shape == SourceShape.ABSTRACT_CLASS) {

            return JavacAccessorReader.read(typeElement, shape);
        }
        return instanceFields(typeElement);
    }

    private static List<SourceProperty> recordComponents(final TypeElement typeElement) {

        final List<SourceProperty> properties = new ArrayList<>();

        for (final Element enclosed: typeElement.getEnclosedElements()) {

            if (enclosed instanceof final RecordComponentElement component) {

                properties
                    .add(new JavacSourceProperty(component, component.asType(), component.getSimpleName().toString()));
            }
        }
        return List.copyOf(properties);
    }

    private static List<SourceProperty> instanceFields(final TypeElement typeElement) {

        final List<SourceProperty> properties = new ArrayList<>();

        for (final Element enclosed: typeElement.getEnclosedElements()) {

            if (enclosed instanceof final VariableElement field
                && enclosed.getKind() == ElementKind.FIELD
                && !field.getModifiers().contains(Modifier.STATIC)) {

                properties.add(new JavacSourceProperty(field, field.asType(), field.getSimpleName().toString()));
            }
        }
        return List.copyOf(properties);
    }
}
