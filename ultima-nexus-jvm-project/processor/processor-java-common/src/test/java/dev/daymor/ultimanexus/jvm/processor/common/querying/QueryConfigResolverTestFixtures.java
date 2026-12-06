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
import java.util.Collections;
import java.util.List;
import java.util.Map;

import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.Name;
import javax.lang.model.element.RecordComponentElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.PrimitiveType;
import javax.lang.model.type.TypeKind;

import dev.daymor.ultimanexus.jvm.processor.common.testing.ElementMocks;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

/**
 * Mock factory helpers shared by {@link QueryConfigResolverTest}.
 *
 * <p>
 * Centralises the JSR-269 element mocks needed to drive
 * {@link QueryConfigResolver} without standing up a full
 * annotation-processing round.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
final class QueryConfigResolverTestFixtures {

    /** {@code @Queryable} annotation FQN. */
    static final String QUERYABLE_FQN = "dev.daymor.ultimanexus.jvm.annotation.Queryable";

    /** {@code @Filter} annotation FQN. */
    static final String FILTER_FQN = "dev.daymor.ultimanexus.jvm.annotation.Filter";

    /** jspecify nullable annotation FQN. */
    static final String NULLABLE_FQN = "org.jspecify.annotations.Nullable";

    /** {@code @Queryable#filterable} attribute name. */
    static final String FILTERABLE_ATTR = "filterable";

    /** {@code @Queryable#fields} attribute name. */
    static final String FIELDS_ATTR = "fields";

    /** {@code @FilterableFields#include} attribute name. */
    static final String INCLUDE_ATTR = "include";

    /** {@code @FilterableFields#exclude} attribute name. */
    static final String EXCLUDE_ATTR = "exclude";

    /** {@code @Filter#operators} attribute name. */
    static final String OPERATORS_ATTR = "operators";

    /** {@code java.lang.String} FQN constant for the type-mock builders. */
    static final String STRING_FQN = "java.lang.String";

    /** {@code java.lang.Number} FQN constant — superclass marker for boxed numerics. */
    static final String NUMBER_FQN = "java.lang.Number";

    /** {@code java.util.Set} FQN constant — collection container for traversal cases. */
    static final String SET_FQN = "java.util.Set";

    /** {@code @GenerateEntity} annotation FQN — marks the element type as a generated entity. */
    static final String GENERATE_ENTITY_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateEntity";

    /** {@code @Filter#traversable} attribute name. */
    static final String TRAVERSABLE_ATTR = "traversable";

    private QueryConfigResolverTestFixtures() {

        // Not instantiable
    }

    static TypeElement recordWithComponents(final RecordComponentElement... components) {

        final TypeElement type = mock(TypeElement.class);
        givenQueryable(type, true);
        given(type.getKind()).willReturn(ElementKind.RECORD);
        doReturn(List.of(components)).when(type).getEnclosedElements();
        return type;
    }

    static TypeElement recordWithComponentsAndFields(
        final List<String> include, final List<String> exclude, final RecordComponentElement... components) {

        final TypeElement type = mock(TypeElement.class);
        givenQueryableWithFields(type, include, exclude);
        given(type.getKind()).willReturn(ElementKind.RECORD);
        doReturn(List.of(components)).when(type).getEnclosedElements();
        return type;
    }

    static void givenQueryable(final TypeElement type, final boolean filterable) {

        final AnnotationMirror queryable = QueryAnnotationMocks.annotationWithAttributes(QUERYABLE_FQN,
            Map.of(FILTERABLE_ATTR, QueryAnnotationMocks.booleanValue(filterable)));
        doReturn(List.of(queryable)).when(type).getAnnotationMirrors();
    }

    static
        void givenQueryableWithFields(final TypeElement type, final List<String> include, final List<String> exclude) {

        final AnnotationMirror filterableFields = QueryAnnotationMocks
            .annotationAttributesOnly(Map.of(INCLUDE_ATTR, QueryAnnotationMocks.stringArrayValue(include), EXCLUDE_ATTR,
                QueryAnnotationMocks.stringArrayValue(exclude)));
        final AnnotationValue nestedValue = mock(AnnotationValue.class);
        given(nestedValue.getValue()).willReturn(filterableFields);
        final AnnotationMirror queryable = QueryAnnotationMocks.annotationWithAttributes(QUERYABLE_FQN,
            Map.of(FILTERABLE_ATTR, QueryAnnotationMocks.booleanValue(true), FIELDS_ATTR, nestedValue));
        doReturn(List.of(queryable)).when(type).getAnnotationMirrors();
    }

    static RecordComponentElement stringComponent(
        final String name, final boolean nullable, final AnnotationMirror... extraAnnotations) {

        return declaredFqnComponent(name, STRING_FQN, nullable, extraAnnotations);
    }

    static RecordComponentElement skipComponent(final String name) {

        return ElementMocks.createRecordComponentMinimal(name);
    }

    static RecordComponentElement overrideComponent(final String name, final AnnotationMirror filterOverride) {

        final RecordComponentElement component = ElementMocks.createRecordComponentMinimal(name);
        doReturn(List.of(filterOverride)).when(component).getAnnotationMirrors();
        return component;
    }

    static RecordComponentElement comparableFqnComponent(final String name, final String fqn) {

        return declaredFqnComponent(name, fqn, false);
    }

    static RecordComponentElement identityFqnComponent(final String name, final String fqn) {

        return declaredFqnComponent(name, fqn, false);
    }

    static RecordComponentElement enumComponent(final String name, final String fqn) {

        final RecordComponentElement component = ElementMocks.createRecordComponentMinimal(name);
        final TypeElement targetType = stubFqnAndKind(fqn, ElementKind.ENUM);
        final DeclaredType declaredType = declaredFor(targetType);
        given(component.asType()).willReturn(declaredType);
        doReturn(List.of()).when(component).getAnnotationMirrors();
        return component;
    }

    static RecordComponentElement numberSubtypeComponent(final String name, final String fqn) {

        final RecordComponentElement component = ElementMocks.createRecordComponentMinimal(name);
        final TypeElement targetType = stubFqn(fqn);
        attachNumberSuperclass(targetType);
        final DeclaredType declaredType = declaredFor(targetType);
        given(component.asType()).willReturn(declaredType);
        doReturn(List.of()).when(component).getAnnotationMirrors();
        return component;
    }

    static RecordComponentElement primitiveComponent(final String name, final TypeKind kind) {

        final RecordComponentElement component = ElementMocks.createRecordComponentMinimal(name);
        final PrimitiveType primitive = mock(PrimitiveType.class);
        given(primitive.getKind()).willReturn(kind);
        given(component.asType()).willReturn(primitive);
        doReturn(List.of()).when(component).getAnnotationMirrors();
        return component;
    }

    static RecordComponentElement collectionOfEntityComponentCardinalityOnly(final String name) {

        return collectionOfEntityComponent(name, false);
    }

    static RecordComponentElement traversableCollectionOfEntityComponent(
        final String name, final Element... elementMembers) {

        return collectionOfEntityComponent(name, true, elementMembers);
    }

    private static RecordComponentElement collectionOfEntityComponent(
        final String name, final boolean traversable, final Element... elementMembers) {

        final TypeElement elementType = mock(TypeElement.class);
        final AnnotationMirror generateEntity = QueryAnnotationMocks.annotationMarker(GENERATE_ENTITY_FQN);
        doReturn(List.of(generateEntity)).when(elementType).getAnnotationMirrors();

        if (traversable) {

            given(elementType.getKind()).willReturn(ElementKind.RECORD);
            doReturn(List.of(elementMembers)).when(elementType).getEnclosedElements();
        }
        final RecordComponentElement component = ElementMocks.createRecordComponentMinimal(name);
        final TypeElement setType = stubFqn(SET_FQN);
        final DeclaredType elementDeclared = mock(DeclaredType.class);
        doReturn(elementType).when(elementDeclared).asElement();
        final DeclaredType setDeclared = mock(DeclaredType.class);
        doReturn(setType).when(setDeclared).asElement();
        doReturn(List.of(elementDeclared)).when(setDeclared).getTypeArguments();
        given(component.asType()).willReturn(setDeclared);

        if (traversable) {

            doReturn(List.of(QueryAnnotationMocks.annotationWithAttributes(FILTER_FQN,
                Map.of(TRAVERSABLE_ATTR, QueryAnnotationMocks.booleanValue(true))))).when(component)
                .getAnnotationMirrors();
        } else {

            doReturn(List.of()).when(component).getAnnotationMirrors();
        }
        return component;
    }

    private static RecordComponentElement declaredFqnComponent(
        final String name, final String fqn, final boolean nullable, final AnnotationMirror... extraAnnotations) {

        final RecordComponentElement component = ElementMocks.createRecordComponentMinimal(name);
        final TypeElement targetType = stubFqn(fqn);
        final DeclaredType declaredType = declaredFor(targetType);
        given(component.asType()).willReturn(declaredType);
        attachAnnotations(component, nullable, extraAnnotations);
        return component;
    }

    private static TypeElement stubFqn(final String fqn) {

        final Name fqnName = ElementMocks.mockName(fqn);
        final TypeElement targetType = mock(TypeElement.class);
        given(targetType.getQualifiedName()).willReturn(fqnName);
        return targetType;
    }

    private static TypeElement stubFqnAndKind(final String fqn, final ElementKind kind) {

        final TypeElement targetType = stubFqn(fqn);
        given(targetType.getKind()).willReturn(kind);
        return targetType;
    }

    private static void attachNumberSuperclass(final TypeElement targetType) {

        final TypeElement numberType = stubFqn(NUMBER_FQN);
        final DeclaredType numberDeclared = mock(DeclaredType.class);
        given(numberDeclared.getKind()).willReturn(TypeKind.DECLARED);
        doReturn(numberType).when(numberDeclared).asElement();
        doReturn(numberDeclared).when(targetType).getSuperclass();
    }

    private static DeclaredType declaredFor(final TypeElement targetType) {

        final DeclaredType declaredType = mock(DeclaredType.class);
        given(declaredType.getKind()).willReturn(TypeKind.DECLARED);
        doReturn(targetType).when(declaredType).asElement();
        return declaredType;
    }

    private static void attachAnnotations(
        final RecordComponentElement component, final boolean nullable, final AnnotationMirror... extras) {

        final List<AnnotationMirror> mirrors = new ArrayList<>(extras.length + 1);

        if (nullable) {

            mirrors.add(QueryAnnotationMocks.annotationMarker(NULLABLE_FQN));
        }
        Collections.addAll(mirrors, extras);
        doReturn(mirrors).when(component).getAnnotationMirrors();
    }
}
