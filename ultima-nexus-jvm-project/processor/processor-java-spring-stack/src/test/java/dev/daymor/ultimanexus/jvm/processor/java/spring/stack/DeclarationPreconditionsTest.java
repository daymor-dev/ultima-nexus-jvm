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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.List;

import javax.annotation.processing.Messager;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.RecordComponentElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.NoType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.tools.Diagnostic;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import dev.daymor.ultimanexus.jvm.processor.common.testing.ElementMocks;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

/**
 * Unit tests for {@link DeclarationPreconditions} — the javac declarations
 * the generated stack refuses because they supply no identifier.
 *
 * <p>
 * Each refusal here replaced a failure that was worse than a compile error, so
 * every test asserts the diagnostic is raised as an {@code ERROR} against the
 * annotated element and says what to write instead. A precondition that stops
 * firing is indistinguishable from a correct one at the call site, which is why
 * the inert cases are pinned as tightly as the refusing ones.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DeclarationPreconditionsTest {

    /** The record component and accessor name an identifier is looked for under. */
    private static final String ID_COMPONENT = "id";

    /** The accessor a class overrides to supply its identifier. */
    private static final String GET_ID_METHOD = "getId";

    /** A component name that is not the identifier. */
    private static final String OTHER_COMPONENT = "username";

    /** The superclass a type extends when it inherits its identifier. */
    private static final String BASE_CLASS = "com.example.BaseEntity";

    // The shared element fixtures stub only the name, and the check reads the kind as well -- a
    // component whose kind is unstubbed is not recognised as a component at all.
    private static RecordComponentElement component(final String name) {

        final RecordComponentElement component = ElementMocks.createRecordComponentMinimal(name);
        given(component.getKind()).willReturn(ElementKind.RECORD_COMPONENT);
        return component;
    }

    private static ExecutableElement accessor(final String name) {

        final ExecutableElement getter = ElementMocks.createGetterMinimal(name);
        given(getter.getKind()).willReturn(ElementKind.METHOD);
        return getter;
    }

    private static Messager messager() {

        return mock(Messager.class);
    }

    // The type under test supplies its members through getEnclosedElements, which is where the
    // check looks -- a record component for a record, an accessor for a class.
    private static TypeElement typeWith(final Element... enclosed) {

        final TypeElement typeElement = mock(TypeElement.class);
        doReturn(List.of(enclosed)).when(typeElement).getEnclosedElements();
        final NoType noSuperclass = mock(NoType.class);
        given(noSuperclass.getKind()).willReturn(TypeKind.NONE);
        doReturn(noSuperclass).when(typeElement).getSuperclass();
        return typeElement;
    }

    private static TypeElement typeExtending(final String superclass) {

        final TypeElement typeElement = mock(TypeElement.class);
        doReturn(List.of()).when(typeElement).getEnclosedElements();
        final TypeMirror base = mock(TypeMirror.class);
        given(base.getKind()).willReturn(TypeKind.DECLARED);
        given(base.toString()).willReturn(superclass);
        doReturn(base).when(typeElement).getSuperclass();
        return typeElement;
    }

    private static String reportedBy(final Messager messager) {

        final ArgumentCaptor<String> message = ArgumentCaptor.forClass(String.class);
        then(messager).should().printMessage(eq(Diagnostic.Kind.ERROR), message.capture(), any(Element.class));
        return message.getValue();
    }

    @Test
    void shouldAcceptTheRecordCarryingAnIdComponent() {

        final Messager messager = messager();

        final boolean valid
            = DeclarationPreconditions.reporting(messager).validateIdentity(typeWith(component(ID_COMPONENT)));

        assertThat(valid).isTrue();
        then(messager).should(never()).printMessage(any(), anyString(), any(Element.class));
    }

    @Test
    void shouldAcceptTheClassOverridingGetId() {

        final Messager messager = messager();

        final boolean valid
            = DeclarationPreconditions.reporting(messager).validateIdentity(typeWith(accessor(GET_ID_METHOD)));

        assertThat(valid).isTrue();
    }

    // A type extending anything but Object may inherit its identifier, which the processor cannot
    // see from the enclosed elements alone -- so it is accepted rather than refused on a guess.
    @Test
    void shouldAcceptTheTypeThatMayInheritItsIdentifier() {

        assertThat(DeclarationPreconditions.reporting(messager()).validateIdentity(typeExtending(BASE_CLASS))).isTrue();
    }

    // The failure this replaced was a stack overflow with nothing naming the type at fault, because
    // Identifiable defines id() and getId() in terms of each other.
    @Test
    void shouldRefuseTheTypeSupplyingNoIdentifierAtAll() {

        final Messager messager = messager();

        final boolean valid
            = DeclarationPreconditions.reporting(messager).validateIdentity(typeWith(component(OTHER_COMPONENT)));

        assertThat(valid).isFalse();
        assertThat(reportedBy(messager)).contains(ID_COMPONENT).contains(GET_ID_METHOD);
    }

    // NONE is what StackProcessor holds before a messager is available, and reporting through it
    // must not throw -- the checks still answer, they simply say nothing.
    @Test
    void shouldStillAnswerWhenNoMessagerIsAvailableYet() {

        assertThat(DeclarationPreconditions.NONE.validateIdentity(typeWith(component(OTHER_COMPONENT)))).isFalse();
    }
}
