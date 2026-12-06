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

package dev.daymor.ultimanexus.jvm.processor.common.privacy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Name;
import javax.lang.model.element.RecordComponentElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeMirror;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.testing.ElementMocks;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

/**
 * Builds the {@code javax.lang.model} mocks the privacy resolver and graph
 * scanner tests run against.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class PrivacyElementMocks {

    /** The {@code subject} attribute name. */
    static final String SUBJECT_ATTR = "subject";

    /** The {@code @PersonalData} annotation FQN. */
    static final String PERSONAL_DATA_FQN = "dev.daymor.ultimanexus.jvm.annotation.PersonalData";

    /** The JDK set type a collection component is modelled with. */
    private static final String SET_FQN = "java.util.Set";

    private PrivacyElementMocks() {

        // Not instantiable
    }

    /**
     * Creates a record type element carrying the supplied components.
     *
     * @param  simpleName the record's simple name.
     * @param  components its record components.
     * @return            the mocked type element.
     */
    static TypeElement recordType(final String simpleName, final Element... components) {

        return typeElement(simpleName, ElementKind.RECORD, false, components);
    }

    /**
     * Creates a record type element annotated
     * {@code @PersonalData(subject = true)}.
     *
     * @param  simpleName the record's simple name.
     * @param  components its record components.
     * @return            the mocked type element.
     */
    static TypeElement subjectRecord(final String simpleName, final Element... components) {

        return typeElement(simpleName, ElementKind.RECORD, true, components);
    }

    /**
     * Creates a class type element carrying the supplied fields.
     *
     * @param  simpleName the class's simple name.
     * @param  fields     its instance fields.
     * @return            the mocked type element.
     */
    static TypeElement classType(final String simpleName, final Element... fields) {

        return typeElement(simpleName, ElementKind.CLASS, false, fields);
    }

    /**
     * Creates a record component carrying no {@code @PersonalData}.
     *
     * @param  name the component name.
     * @return      the mocked component.
     */
    static RecordComponentElement plainComponent(final String name) {

        return component(name, null, null);
    }

    /**
     * Creates a record component annotated with a bare
     * {@code @PersonalData}.
     *
     * @param  name the component name.
     * @return      the mocked component.
     */
    static RecordComponentElement personalComponent(final String name) {

        return component(name, personalDataMirror("", false), null);
    }

    /**
     * Creates a record component annotated with a configured
     * {@code @PersonalData}.
     *
     * @param  name         the component name.
     * @param  anonymizedAs the anonymized replacement literal.
     * @param  encrypted    whether the field is encrypted at rest.
     * @return              the mocked component.
     */
    static RecordComponentElement personalComponent(
        final String name, final String anonymizedAs, final boolean encrypted) {

        return component(name, personalDataMirror(anonymizedAs, encrypted), null);
    }

    /**
     * Creates a record component whose type references another entity.
     *
     * @param  name   the component name.
     * @param  target the referenced entity's type element.
     * @return        the mocked component.
     */
    static RecordComponentElement referenceComponent(final String name, final TypeElement target) {

        return component(name, null, declaredTypeOf(target));
    }

    /**
     * Creates a record component holding a collection of another entity.
     *
     * @param  name   the component name.
     * @param  target the referenced entity's type element.
     * @return        the mocked component.
     */
    static RecordComponentElement collectionComponent(final String name, final TypeElement target) {

        return component(name, null, collectionOf(target));
    }

    /**
     * Creates an instance field annotated with a bare
     * {@code @PersonalData}.
     *
     * @param  name the field name.
     * @return      the mocked field.
     */
    static VariableElement personalField(final String name) {

        final VariableElement field = mock(VariableElement.class);
        final Name simpleName = ElementMocks.mockName(name);
        given(field.getSimpleName()).willReturn(simpleName);
        given(field.getKind()).willReturn(ElementKind.FIELD);
        doReturn(Set.of()).when(field).getModifiers();
        doReturn(List.of(personalDataMirror("", false))).when(field).getAnnotationMirrors();
        ElementMocks.stubNoTypeUseAnnotations(field);
        return field;
    }

    static TypeElement typeElement(
        final String simpleName, final ElementKind kind, final boolean subject, final Element... enclosed) {

        final TypeElement type = mock(TypeElement.class);
        final Name name = ElementMocks.mockName(simpleName);
        given(type.getSimpleName()).willReturn(name);
        final Name qualifiedName = ElementMocks.mockName("com.example." + simpleName);
        given(type.getQualifiedName()).willReturn(qualifiedName);
        given(type.getKind()).willReturn(kind);
        doReturn(List.of(enclosed)).when(type).getEnclosedElements();

        if (subject) {

            doReturn(List.of(subjectMirror())).when(type).getAnnotationMirrors();
        } else {

            doReturn(List.of()).when(type).getAnnotationMirrors();
        }
        ElementMocks.stubNoTypeUseAnnotations(type);
        return type;
    }

    static RecordComponentElement component(
        final String name, final @Nullable AnnotationMirror mirror, final @Nullable TypeMirror type) {

        final RecordComponentElement element = mock(RecordComponentElement.class);
        final Name simpleName = ElementMocks.mockName(name);
        given(element.getSimpleName()).willReturn(simpleName);

        if (mirror == null) {

            doReturn(List.of()).when(element).getAnnotationMirrors();
        } else {

            doReturn(List.of(mirror)).when(element).getAnnotationMirrors();
        }

        if (type == null) {

            ElementMocks.stubNoTypeUseAnnotations(element);
        } else {

            given(element.asType()).willReturn(type);
        }
        return element;
    }

    private static DeclaredType declaredTypeOf(final TypeElement target) {

        final DeclaredType declared = mock(DeclaredType.class);
        given(declared.asElement()).willReturn(target);
        doReturn(List.of()).when(declared).getTypeArguments();
        return declared;
    }

    private static DeclaredType collectionOf(final TypeElement target) {

        final TypeElement setElement = mock(TypeElement.class);
        final Name setName = ElementMocks.mockName(SET_FQN);
        given(setElement.getQualifiedName()).willReturn(setName);
        final DeclaredType declared = mock(DeclaredType.class);
        given(declared.asElement()).willReturn(setElement);
        doReturn(List.of(declaredTypeOf(target))).when(declared).getTypeArguments();
        return declared;
    }

    private static AnnotationMirror subjectMirror() {

        return mirrorWith(PERSONAL_DATA_FQN, Map.of(SUBJECT_ATTR, booleanValue(true)));
    }

    private static AnnotationMirror personalDataMirror(final String anonymizedAs, final boolean encrypted) {

        final Map<String, AnnotationValue> attributes = new LinkedHashMap<>();

        if (!anonymizedAs.isEmpty()) {

            attributes.put("anonymizedAs", stringValue(anonymizedAs));
        }

        if (encrypted) {

            attributes.put("encrypted", booleanValue(true));
        }
        return mirrorWith(PERSONAL_DATA_FQN, attributes);
    }

    static AnnotationMirror mirrorWith(final String annotationFqn, final Map<String, AnnotationValue> attributes) {

        final AnnotationMirror mirror = mock(AnnotationMirror.class);
        final DeclaredType annotationType = mock(DeclaredType.class);
        given(annotationType.toString()).willReturn(annotationFqn);
        final TypeElement annotationElement = mock(TypeElement.class);
        doReturn(List.of()).when(annotationElement).getAnnotationMirrors();
        given(annotationType.asElement()).willReturn(annotationElement);
        given(mirror.getAnnotationType()).willReturn(annotationType);
        final Map<ExecutableElement, AnnotationValue> values = new LinkedHashMap<>();

        for (final Map.Entry<String, AnnotationValue> entry: attributes.entrySet()) {

            values.put(executable(entry.getKey()), entry.getValue());
        }
        doReturn(values).when(mirror).getElementValues();
        return mirror;
    }

    private static ExecutableElement executable(final String name) {

        final ExecutableElement element = mock(ExecutableElement.class);
        final Name simpleName = ElementMocks.mockName(name);
        given(element.getSimpleName()).willReturn(simpleName);
        return element;
    }

    static AnnotationValue stringValue(final String value) {

        final AnnotationValue annotationValue = mock(AnnotationValue.class);
        given(annotationValue.getValue()).willReturn(value);
        return annotationValue;
    }

    static AnnotationValue booleanValue(final boolean value) {

        final AnnotationValue annotationValue = mock(AnnotationValue.class);
        given(annotationValue.getValue()).willReturn(value);
        return annotationValue;
    }
}
