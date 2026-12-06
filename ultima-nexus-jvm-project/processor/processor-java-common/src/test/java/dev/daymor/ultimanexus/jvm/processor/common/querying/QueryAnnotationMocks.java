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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Name;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.DeclaredType;

import dev.daymor.ultimanexus.jvm.processor.common.testing.ElementMocks;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

/**
 * Annotation-mirror and annotation-value mock factory helpers
 * shared by the query resolver tests.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class QueryAnnotationMocks {

    private QueryAnnotationMocks() {

        // Not instantiable
    }

    static AnnotationMirror annotationMarker(final String fqn) {

        final AnnotationMirror mirror = mock(AnnotationMirror.class);
        final DeclaredType declaredType = mock(DeclaredType.class);
        given(declaredType.toString()).willReturn(fqn);
        given(mirror.getAnnotationType()).willReturn(declaredType);
        return mirror;
    }

    static AnnotationMirror annotationWithAttributes(final String fqn, final Map<String, AnnotationValue> attributes) {

        final AnnotationMirror mirror = mock(AnnotationMirror.class);
        final DeclaredType declaredType = mock(DeclaredType.class);
        given(declaredType.toString()).willReturn(fqn);
        given(mirror.getAnnotationType()).willReturn(declaredType);
        attachElementValues(mirror, attributes);
        return mirror;
    }

    static AnnotationMirror annotationAttributesOnly(final Map<String, AnnotationValue> attributes) {

        final AnnotationMirror mirror = mock(AnnotationMirror.class);
        attachElementValues(mirror, attributes);
        return mirror;
    }

    static AnnotationValue booleanValue(final boolean value) {

        final AnnotationValue annotationValue = mock(AnnotationValue.class);
        given(annotationValue.getValue()).willReturn(value);
        return annotationValue;
    }

    static AnnotationValue stringValue(final String value) {

        final AnnotationValue annotationValue = mock(AnnotationValue.class);
        given(annotationValue.getValue()).willReturn(value);
        return annotationValue;
    }

    static AnnotationValue stringArrayValue(final List<String> values) {

        final List<AnnotationValue> elements = new ArrayList<>(values.size());

        for (final String value: values) {

            final AnnotationValue element = mock(AnnotationValue.class);
            given(element.getValue()).willReturn(value);
            elements.add(element);
        }
        final AnnotationValue array = mock(AnnotationValue.class);
        given(array.getValue()).willReturn(elements);
        return array;
    }

    static AnnotationValue enumArrayValue(final String... names) {

        final List<AnnotationValue> elements = new ArrayList<>(names.length);

        for (final String name: names) {

            final AnnotationValue element = mock(AnnotationValue.class);
            final VariableElement enumConstant = mock(VariableElement.class);
            final Name simpleName = ElementMocks.mockName(name);
            given(enumConstant.getSimpleName()).willReturn(simpleName);
            given(element.getValue()).willReturn(enumConstant);
            elements.add(element);
        }
        final AnnotationValue array = mock(AnnotationValue.class);
        given(array.getValue()).willReturn(elements);
        return array;
    }

    private static
        void attachElementValues(final AnnotationMirror mirror, final Map<String, AnnotationValue> attributes) {

        final Map<ExecutableElement, AnnotationValue> elementValues = new LinkedHashMap<>();

        for (final Map.Entry<String, AnnotationValue> attr: attributes.entrySet()) {

            final ExecutableElement key = mock(ExecutableElement.class);
            final Name keyName = ElementMocks.mockName(attr.getKey());
            given(key.getSimpleName()).willReturn(keyName);
            elementValues.put(key, attr.getValue());
        }
        doReturn(elementValues).when(mirror).getElementValues();
    }
}
