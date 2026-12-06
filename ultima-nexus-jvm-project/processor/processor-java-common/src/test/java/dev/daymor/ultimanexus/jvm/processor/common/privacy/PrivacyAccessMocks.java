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

import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.RecordComponentElement;
import javax.lang.model.element.TypeElement;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

/**
 * Builds the {@code javax.lang.model} mocks for the access roles and the subject-identifier marker, which the
 * privacy resolver tests run against alongside {@link PrivacyElementMocks}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class PrivacyAccessMocks {

    /** The {@code accessRoles} attribute name. */
    private static final String ACCESS_ROLES_ATTR = "accessRoles";

    /** The {@code @SubjectId} annotation FQN. */
    private static final String SUBJECT_ID_FQN = "dev.daymor.ultimanexus.jvm.annotation.SubjectId";

    private PrivacyAccessMocks() {

        // Not instantiable
    }

    /**
     * Creates a record type element annotated {@code @PersonalData(subject = true, accessRoles = ...)}.
     *
     * @param  simpleName  the record's simple name.
     * @param  accessRoles the roles the annotation admits besides the subject.
     * @param  components  its record components.
     * @return             the mocked type element.
     */
    static TypeElement subjectRecordAdmitting(
        final String simpleName, final List<String> accessRoles, final Element... components) {

        final TypeElement type = PrivacyElementMocks.typeElement(simpleName, ElementKind.RECORD, false, components);
        final Map<String, AnnotationValue> attributes = new LinkedHashMap<>();
        attributes.put(PrivacyElementMocks.SUBJECT_ATTR, PrivacyElementMocks.booleanValue(true));
        attributes.put(ACCESS_ROLES_ATTR, arrayValue(accessRoles));
        doReturn(List.of(PrivacyElementMocks.mirrorWith(PrivacyElementMocks.PERSONAL_DATA_FQN, attributes))).when(type)
            .getAnnotationMirrors();
        return type;
    }

    /**
     * Creates a record component annotated {@code @SubjectId}: the subject's identifier held as a plain value.
     *
     * @param  name the component name.
     * @return      the mocked component.
     */
    static RecordComponentElement subjectIdComponent(final String name) {

        return PrivacyElementMocks.component(name, PrivacyElementMocks.mirrorWith(SUBJECT_ID_FQN, Map.of()), null);
    }

    private static AnnotationValue arrayValue(final List<String> values) {

        final AnnotationValue annotationValue = mock(AnnotationValue.class);
        final List<AnnotationValue> elements = values.stream().map(PrivacyElementMocks::stringValue).toList();
        given(annotationValue.getValue()).willReturn(elements);
        return annotationValue;
    }
}
