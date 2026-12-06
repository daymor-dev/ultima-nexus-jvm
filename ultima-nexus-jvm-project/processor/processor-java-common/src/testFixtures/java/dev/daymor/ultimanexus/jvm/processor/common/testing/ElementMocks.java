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

package dev.daymor.ultimanexus.jvm.processor.common.testing;

import java.util.List;
import java.util.Set;

import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ElementVisitor;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.Name;
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.RecordComponentElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.TypeMirror;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

/**
 * Factory methods for creating {@code javax.lang.model} mock objects
 * commonly needed by annotation processor tests.
 *
 * <p>
 * This class eliminates duplication of mock setup code across
 * processor test classes by providing reusable builders for
 * {@link Name}, {@link PackageElement}, {@link VariableElement},
 * {@link ExecutableElement}, and {@link RecordComponentElement}
 * mocks.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ElementMocks {

    private ElementMocks() {}

    /**
     * Returns a {@link Name} carrying the given value.
     *
     * <p>
     * A real implementation rather than a mock, because {@code Name} extends
     * {@link CharSequence} and the processors compare one by content:
     * {@code "id".contentEquals(name)} reads {@code length()} and
     * {@code charAt(int)}, which on a mock answer {@code 0} and leave every
     * comparison false no matter what the name is. A test built on that mock
     * passes for the wrong reason — it takes the "name did not match" branch
     * even when the name does match.
     * </p>
     *
     * @param  value the string value for the name
     * @return       a name comparing equal to that value
     */
    public static Name mockName(final String value) {

        return new StringName(value);
    }

    /**
     * Creates a mock {@link PackageElement} that correctly delegates
     * its {@code accept()} call to
     * {@link ElementVisitor#visitPackage}.
     *
     * @param  packageName the qualified package name
     * @return             a visitable mock {@link PackageElement}
     */
    public static PackageElement createVisitablePackageElement(final String packageName) {

        final PackageElement pkgElement = mock(PackageElement.class);
        final Name pkgName = mockName(packageName);
        given(pkgElement.getQualifiedName()).willReturn(pkgName);
        willAnswer(invocation -> {

            @SuppressWarnings("unchecked")
            final ElementVisitor<Object, Object> visitor = invocation.getArgument(0);
            final Object param = invocation.getArgument(1);
            return visitor.visitPackage(pkgElement, param);
        }).given(pkgElement).accept(any(), any());
        return pkgElement;
    }

    /**
     * Stubs an element and its type mirror to return empty annotation
     * mirror lists. This is the most common setup for elements that
     * carry no annotations.
     *
     * @param element the element to stub
     */
    public static void stubLeafAnnotations(final Element element) {

        doReturn(List.of()).when(element).getAnnotationMirrors();
        stubNoTypeUseAnnotations(element);
    }

    /**
     * Stubs only an element's <em>type</em> to carry no annotations, leaving its
     * declaration-site mirrors untouched.
     *
     * <p>
     * The neutral reader looks at both positions, because a type-use annotation
     * lands on the type rather than the element. A mock that stubs only
     * {@code getAnnotationMirrors()} therefore returns {@code null} from
     * {@code asType()} and fails inside the reader — use this on any element mock
     * whose declaration-site mirrors are stubbed deliberately.
     * </p>
     *
     * {@snippet :
     *
     * ElementMocks.stubNoTypeUseAnnotations(typeElement);
     * }
     *
     * @param element the element whose type mirror is stubbed
     */
    public static void stubNoTypeUseAnnotations(final Element element) {

        final TypeMirror typeMirror = mock(TypeMirror.class);
        given(element.asType()).willReturn(typeMirror);
        doReturn(List.of()).when(typeMirror).getAnnotationMirrors();
    }

    /**
     * Creates a mock {@link VariableElement} representing a
     * non-static field with the given name and a stubbed type mirror.
     * Use {@link #stubLeafAnnotations(Element)} separately if
     * annotation mirrors are also needed.
     *
     * @param  fieldName the simple name of the field
     * @return           a mock field element
     */
    public static VariableElement createField(final String fieldName) {

        final VariableElement field = mock(VariableElement.class);
        final Name name = mockName(fieldName);
        final TypeMirror fieldType = mock(TypeMirror.class);

        given(field.getKind()).willReturn(ElementKind.FIELD);
        given(field.getModifiers()).willReturn(Set.of());
        given(field.getSimpleName()).willReturn(name);
        given(field.asType()).willReturn(fieldType);
        return field;
    }

    /**
     * Creates a mock {@link VariableElement} representing a
     * non-static field with the given name. Only the name, kind,
     * and modifiers are stubbed — no type mirror or annotations.
     *
     * @param  fieldName the simple name of the field
     * @return           a minimal mock field element
     */
    public static VariableElement createFieldMinimal(final String fieldName) {

        final VariableElement field = mock(VariableElement.class);
        final Name name = mockName(fieldName);

        given(field.getKind()).willReturn(ElementKind.FIELD);
        given(field.getModifiers()).willReturn(Set.of());
        given(field.getSimpleName()).willReturn(name);
        return field;
    }

    /**
     * Creates a mock {@link VariableElement} representing a static
     * field.
     *
     * @return a mock static field element
     */
    public static VariableElement createStaticField() {

        final VariableElement field = mock(VariableElement.class);
        given(field.getKind()).willReturn(ElementKind.FIELD);
        given(field.getModifiers()).willReturn(Set.of(Modifier.STATIC));
        return field;
    }

    /**
     * Creates a mock {@link ExecutableElement} representing a
     * no-parameter getter with the given name. The return type,
     * annotations on the method and its type are all stubbed.
     *
     * @param  methodName the simple name of the getter
     * @return            a mock getter element
     */
    public static ExecutableElement createGetter(final String methodName) {

        final ExecutableElement getter = mock(ExecutableElement.class);
        final Name name = mockName(methodName);
        final TypeMirror returnType = mock(TypeMirror.class);

        given(getter.getSimpleName()).willReturn(name);
        doReturn(List.of()).when(getter).getParameters();
        given(getter.getReturnType()).willReturn(returnType);
        return getter;
    }

    /**
     * Creates a mock {@link ExecutableElement} representing a
     * no-parameter getter with the given name. Only the name is
     * stubbed — no parameters, return type, or annotations.
     *
     * @param  methodName the simple name of the getter
     * @return            a minimal mock getter element
     */
    public static ExecutableElement createGetterMinimal(final String methodName) {

        final ExecutableElement getter = mock(ExecutableElement.class);
        final Name name = mockName(methodName);
        given(getter.getSimpleName()).willReturn(name);
        return getter;
    }

    /**
     * Creates a mock {@link RecordComponentElement} with the given
     * name and a stubbed type mirror. Use
     * {@link #stubLeafAnnotations(Element)} separately if annotation
     * mirrors are also needed.
     *
     * @param  componentName the simple name of the record component
     * @return               a mock record component element
     */
    public static RecordComponentElement createRecordComponent(final String componentName) {

        final RecordComponentElement component = mock(RecordComponentElement.class);
        final Name name = mockName(componentName);
        final TypeMirror componentType = mock(TypeMirror.class);

        given(component.getSimpleName()).willReturn(name);
        given(component.asType()).willReturn(componentType);
        return component;
    }

    /**
     * Creates a mock {@link RecordComponentElement} with the given
     * name. Only the name is stubbed — no type mirror or
     * annotations.
     *
     * @param  componentName the simple name of the record component
     * @return               a minimal mock record component element
     */
    public static RecordComponentElement createRecordComponentMinimal(final String componentName) {

        final RecordComponentElement component = mock(RecordComponentElement.class);
        final Name name = mockName(componentName);
        given(component.getSimpleName()).willReturn(name);
        return component;
    }

    /**
     * A {@link Name} backed by a string, comparing by content the way the
     * compiler's own names do.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class StringName implements Name {

        /** The characters the name is made of. */
        private final String value;

        private StringName(final String value) {

            this.value = value;
        }

        @Override
        public boolean contentEquals(final CharSequence other) {

            return value.contentEquals(other);
        }

        @Override
        public int length() {

            return value.length();
        }

        @Override
        public char charAt(final int index) {

            return value.charAt(index);
        }

        @Override
        public CharSequence subSequence(final int start, final int end) {

            return value.subSequence(start, end);
        }

        @Override
        public boolean equals(final Object other) {

            return other instanceof final StringName name && value.equals(name.value);
        }

        @Override
        public int hashCode() {

            return value.hashCode();
        }

        @Override
        public String toString() {

            return value;
        }
    }
}
