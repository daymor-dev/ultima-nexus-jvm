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
import java.util.Set;

import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.RecordComponentElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.processor.common.testing.ElementMocks;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link JavacSourceType}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class JavacSourceTypeTest {

    /** The property name shared by the extraction cases. */
    private static final String CODE = "code";

    @Test
    void shouldReportRecordShapeWhenElementIsRecord() {

        final TypeElement typeElement = mock(TypeElement.class);
        given(typeElement.getKind()).willReturn(ElementKind.RECORD);
        given(typeElement.getModifiers()).willReturn(Set.of());

        final SourceShape shape = new JavacSourceType(typeElement).shape();

        assertThat(shape).isEqualTo(SourceShape.RECORD);
    }

    @Test
    void shouldReportInterfaceShapeWhenElementIsInterface() {

        final TypeElement typeElement = mock(TypeElement.class);
        given(typeElement.getKind()).willReturn(ElementKind.INTERFACE);

        final SourceShape shape = new JavacSourceType(typeElement).shape();

        assertThat(shape).isEqualTo(SourceShape.INTERFACE);
    }

    @Test
    void shouldReportAbstractClassShapeWhenClassIsAbstract() {

        final TypeElement typeElement = mock(TypeElement.class);
        given(typeElement.getKind()).willReturn(ElementKind.CLASS);
        given(typeElement.getModifiers()).willReturn(Set.of(Modifier.ABSTRACT));

        final SourceShape shape = new JavacSourceType(typeElement).shape();

        assertThat(shape).isEqualTo(SourceShape.ABSTRACT_CLASS);
    }

    @Test
    void shouldReadRecordComponentsAsPropertiesWhenElementIsRecord() {

        final TypeElement typeElement = mock(TypeElement.class);
        final RecordComponentElement component = ElementMocks.createRecordComponentMinimal(CODE);
        given(typeElement.getKind()).willReturn(ElementKind.RECORD);
        doReturnEnclosed(typeElement, List.of(component));

        final List<SourceProperty> properties = new JavacSourceType(typeElement).properties();

        assertThat(properties).singleElement().extracting(SourceProperty::simpleName).isEqualTo(CODE);
    }

    @Test
    void shouldSkipStaticFieldsWhenElementIsClass() {

        final TypeElement typeElement = mock(TypeElement.class);
        final VariableElement instanceField = ElementMocks.createFieldMinimal(CODE);
        final VariableElement staticField = ElementMocks.createStaticField();
        given(typeElement.getKind()).willReturn(ElementKind.CLASS);
        doReturnEnclosed(typeElement, List.of(instanceField, staticField));

        final List<SourceProperty> properties = new JavacSourceType(typeElement).properties();

        assertThat(properties).singleElement().extracting(SourceProperty::simpleName).isEqualTo(CODE);
    }

    private static void doReturnEnclosed(final TypeElement typeElement, final List<? extends Element> enclosed) {

        doReturn(enclosed).when(typeElement).getEnclosedElements();
    }
}
