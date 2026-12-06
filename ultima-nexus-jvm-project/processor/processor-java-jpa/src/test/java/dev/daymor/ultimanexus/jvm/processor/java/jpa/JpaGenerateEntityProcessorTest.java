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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import java.io.IOException;
import java.io.StringWriter;
import java.util.List;
import java.util.Set;

import javax.annotation.processing.Filer;
import javax.annotation.processing.Messager;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.Name;
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.RecordComponentElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.NoType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeVisitor;
import javax.lang.model.util.Elements;
import javax.tools.Diagnostic;
import javax.tools.JavaFileObject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.processor.common.testing.ElementMocks;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.BDDMockito.willReturn;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

/**
 * Unit tests for {@link JpaGenerateEntityProcessor} annotation processing
 * of {@code @GenerateEntity} to generate JPA entity classes.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class JpaGenerateEntityProcessorTest {

    /** The annotation type constant. */
    private static final String ANNOTATION_TYPE = "dev.daymor.ultimanexus.jvm.annotation.GenerateEntity";

    /** The marker a generated declaration carries, as its annotation type prints it. */
    private static final String GENERATED_ANNOTATION_FQN = "javax.annotation.processing.Generated";

    /** The identifiable interface qualified name. */
    private static final String IDENTIFIABLE_QUALIFIED_NAME
        = "dev.daymor.ultimanexus.jvm.domain.identifiable" + ".Identifiable";

    /** The expected generated entity qualified name. */
    private static final String GENERATED_ENTITY_NAME = "com.example.CompanyEntity";

    /** The source type simple name. */
    private static final String SOURCE_TYPE_NAME = "Company";

    /** The source package name. */
    private static final String SOURCE_PACKAGE = "com.example";

    /** The UUID type name used for ID fields. */
    private static final String UUID_TYPE_NAME = "java.util.UUID";

    /** The UUID simple name. */
    private static final String UUID_SIMPLE_NAME = "UUID";

    /** The id field name. */
    private static final String ID_FIELD_NAME = "id";

    /** The getId getter name. */
    private static final String GET_ID_METHOD_NAME = "getId";

    /** The processor under test. */
    private final JpaGenerateEntityProcessor processor = new JpaGenerateEntityProcessor();

    /** Mock processing environment. */
    @Mock
    private ProcessingEnvironment processingEnv;

    /** Mock element utilities. */
    @Mock
    private Elements elementUtils;

    /** Mock round environment. */
    @Mock
    private RoundEnvironment roundEnv;

    /** Mock annotation type element. */
    @Mock
    private TypeElement annotationType;

    @BeforeEach
    void setUp() {

        processor.init(processingEnv);
    }

    private static DeclaredType createUuidType() {

        final DeclaredType declaredType = mock(DeclaredType.class);
        final TypeElement element = mock(TypeElement.class);
        final Name simpName = ElementMocks.mockName(UUID_SIMPLE_NAME);
        final PackageElement pkg = ElementMocks.createVisitablePackageElement("java.util");
        given(element.getSimpleName()).willReturn(simpName);
        given(element.getEnclosingElement()).willReturn(pkg);

        final NoType noType = mock(NoType.class);
        given(noType.getKind()).willReturn(TypeKind.NONE);
        given(declaredType.getEnclosingType()).willReturn(noType);
        willReturn(List.of()).given(declaredType).getTypeArguments();
        given(declaredType.asElement()).willReturn(element);
        willAnswer(invocation -> {

            @SuppressWarnings("unchecked")
            final TypeVisitor<Object, Object> visitor = invocation.getArgument(0);
            final Object param = invocation.getArgument(1);
            return visitor.visitDeclared(declaredType, param);
        }).given(declaredType).accept(any(), any());
        return declaredType;
    }

    private static TypeElement createGeneratedType() {

        final TypeElement type = mock(TypeElement.class);
        final AnnotationMirror mirror = mock(AnnotationMirror.class);
        // The neutral declaration reports an annotation by the qualified name its type prints,
        // so that is what a fixture standing in for generated output has to answer.
        final DeclaredType declaredType = mock(DeclaredType.class, GENERATED_ANNOTATION_FQN);

        given(mirror.getAnnotationType()).willReturn(declaredType);
        willReturn(List.of(mirror)).given(type).getAnnotationMirrors();
        return type;
    }

    private static TypeElement createInterfaceWithoutId() {

        final TypeElement type = mock(TypeElement.class);
        willReturn(List.of()).given(type).getAnnotationMirrors();
        given(type.getKind()).willReturn(ElementKind.INTERFACE);
        willReturn(List.of()).given(type).getInterfaces();
        return type;
    }

    private static TypeElement createConcreteClassWithoutIdField() {

        final TypeElement type = mock(TypeElement.class);
        willReturn(List.of()).given(type).getAnnotationMirrors();
        given(type.getKind()).willReturn(ElementKind.CLASS);
        given(type.getModifiers()).willReturn(Set.of());
        willReturn(List.of()).given(type).getEnclosedElements();
        return type;
    }

    private static TypeElement createRecordWithoutIdComponent() {

        final TypeElement type = mock(TypeElement.class);
        willReturn(List.of()).given(type).getAnnotationMirrors();
        given(type.getKind()).willReturn(ElementKind.RECORD);
        given(type.getModifiers()).willReturn(Set.of());
        willReturn(List.of()).given(type).getEnclosedElements();
        return type;
    }

    private TypeElement createInterfaceWithIdGetter() {

        final TypeElement type = mock(TypeElement.class);
        final Name typeName = ElementMocks.mockName(SOURCE_TYPE_NAME);
        willReturn(List.of()).given(type).getAnnotationMirrors();
        ElementMocks.stubNoTypeUseAnnotations(type);
        given(type.getKind()).willReturn(ElementKind.INTERFACE);
        given(type.getSimpleName()).willReturn(typeName);

        final PackageElement packageElement = ElementMocks.createVisitablePackageElement(SOURCE_PACKAGE);
        given(type.getEnclosingElement()).willReturn(packageElement);

        final DeclaredType identifiableIface = mock(DeclaredType.class);
        final TypeElement identifiableElement = mock(TypeElement.class);
        final Name identifiableName = ElementMocks.mockName(IDENTIFIABLE_QUALIFIED_NAME);
        given(identifiableElement.getQualifiedName()).willReturn(identifiableName);
        given(identifiableIface.asElement()).willReturn(identifiableElement);
        final DeclaredType uuidTypeArg = createUuidType();
        willReturn(List.of(uuidTypeArg)).given(identifiableIface).getTypeArguments();
        willReturn(List.of(identifiableIface)).given(type).getInterfaces();

        final ExecutableElement getIdMethod = mock(ExecutableElement.class);
        final Name getIdName = ElementMocks.mockName(GET_ID_METHOD_NAME);
        given(getIdMethod.getKind()).willReturn(ElementKind.METHOD);
        given(getIdMethod.getSimpleName()).willReturn(getIdName);
        given(getIdMethod.getModifiers()).willReturn(Set.of());
        willReturn(List.of()).given(getIdMethod).getParameters();
        final DeclaredType returnType = createUuidType();
        given(getIdMethod.getReturnType()).willReturn(returnType);
        given(getIdMethod.asType()).willReturn(returnType);
        willReturn(List.of()).given(getIdMethod).getAnnotationMirrors();
        willReturn(List.of(getIdMethod)).given(type).getEnclosedElements();
        return type;
    }

    private TypeElement createAbstractClassWithIdGetter() {

        final TypeElement type = mock(TypeElement.class);
        final Name typeName = ElementMocks.mockName(SOURCE_TYPE_NAME);
        willReturn(List.of()).given(type).getAnnotationMirrors();
        ElementMocks.stubNoTypeUseAnnotations(type);
        given(type.getKind()).willReturn(ElementKind.CLASS);
        given(type.getModifiers()).willReturn(Set.of(Modifier.ABSTRACT));
        given(type.getSimpleName()).willReturn(typeName);

        final PackageElement packageElement = ElementMocks.createVisitablePackageElement(SOURCE_PACKAGE);
        given(type.getEnclosingElement()).willReturn(packageElement);

        final DeclaredType identifiableIface = mock(DeclaredType.class);
        final TypeElement identifiableElement = mock(TypeElement.class);
        final Name identifiableName = ElementMocks.mockName(IDENTIFIABLE_QUALIFIED_NAME);
        given(identifiableElement.getQualifiedName()).willReturn(identifiableName);
        given(identifiableIface.asElement()).willReturn(identifiableElement);
        final DeclaredType uuidTypeArg = createUuidType();
        willReturn(List.of(uuidTypeArg)).given(identifiableIface).getTypeArguments();
        willReturn(List.of(identifiableIface)).given(type).getInterfaces();

        final ExecutableElement getIdMethod = mock(ExecutableElement.class);
        final Name getIdName = ElementMocks.mockName(GET_ID_METHOD_NAME);
        given(getIdMethod.getKind()).willReturn(ElementKind.METHOD);
        given(getIdMethod.getSimpleName()).willReturn(getIdName);
        given(getIdMethod.getModifiers()).willReturn(Set.of());
        willReturn(List.of()).given(getIdMethod).getParameters();
        final DeclaredType returnType = createUuidType();
        given(getIdMethod.getReturnType()).willReturn(returnType);
        given(getIdMethod.asType()).willReturn(returnType);
        willReturn(List.of()).given(getIdMethod).getAnnotationMirrors();
        willReturn(List.of(getIdMethod)).given(type).getEnclosedElements();
        return type;
    }

    private TypeElement createConcreteClassWithIdField() {

        final TypeElement type = mock(TypeElement.class);
        final Name typeName = ElementMocks.mockName(SOURCE_TYPE_NAME);
        willReturn(List.of()).given(type).getAnnotationMirrors();
        ElementMocks.stubNoTypeUseAnnotations(type);
        given(type.getKind()).willReturn(ElementKind.CLASS);
        given(type.getModifiers()).willReturn(Set.of());
        given(type.getSimpleName()).willReturn(typeName);

        final PackageElement packageElement = ElementMocks.createVisitablePackageElement(SOURCE_PACKAGE);
        given(type.getEnclosingElement()).willReturn(packageElement);

        final VariableElement idField = mock(VariableElement.class);
        final Name idName = ElementMocks.mockName(ID_FIELD_NAME);
        final DeclaredType idType = createUuidType();
        given(idField.getSimpleName()).willReturn(idName);
        given(idField.getKind()).willReturn(ElementKind.FIELD);
        given(idField.getModifiers()).willReturn(Set.of(Modifier.PRIVATE));
        given(idField.asType()).willReturn(idType);
        willReturn(List.of()).given(idField).getAnnotationMirrors();
        willReturn(List.of(idField)).given(type).getEnclosedElements();
        return type;
    }

    private TypeElement createRecordWithIdComponent() {

        final TypeElement type = mock(TypeElement.class);
        final Name typeName = ElementMocks.mockName(SOURCE_TYPE_NAME);
        willReturn(List.of()).given(type).getAnnotationMirrors();
        ElementMocks.stubNoTypeUseAnnotations(type);
        given(type.getKind()).willReturn(ElementKind.RECORD);
        given(type.getModifiers()).willReturn(Set.of());
        given(type.getSimpleName()).willReturn(typeName);

        final PackageElement packageElement = ElementMocks.createVisitablePackageElement(SOURCE_PACKAGE);
        given(type.getEnclosingElement()).willReturn(packageElement);

        final RecordComponentElement idComponent = mock(RecordComponentElement.class);
        final Name idName = ElementMocks.mockName(ID_FIELD_NAME);
        final DeclaredType idType = createUuidType();
        given(idComponent.getSimpleName()).willReturn(idName);
        given(idComponent.asType()).willReturn(idType);
        willReturn(List.of()).given(idComponent).getAnnotationMirrors();
        willReturn(List.of(idComponent)).given(type).getEnclosedElements();
        return type;
    }

    private void stubFilerForSuccessfulWrite(final Filer filer) throws IOException {

        final JavaFileObject javaFileObject = mock(JavaFileObject.class);
        given(filer.createSourceFile(any(), any(Element[].class))).willReturn(javaFileObject);
        given(javaFileObject.openWriter()).willReturn(new StringWriter());
    }

    private void stubProcessingRound(final TypeElement typeElement) {

        given(processingEnv.getElementUtils()).willReturn(elementUtils);
        given(elementUtils.getTypeElement(ANNOTATION_TYPE)).willReturn(annotationType);
        stubTriggerName();
        willReturn(Set.of(typeElement)).given(roundEnv).getElementsAnnotatedWith(annotationType);
    }

    private void stubTriggerName() {

        final Name qualifiedName = mock(Name.class);
        given(qualifiedName.toString()).willReturn(ANNOTATION_TYPE);
        given(annotationType.getQualifiedName()).willReturn(qualifiedName);
    }

    @Test
    void shouldSupportEveryAnnotationWhenBundlesMayBeDeclaredAnywhere() {

        // Arrange & Act
        final Set<String> types = processor.getSupportedAnnotationTypes();

        // Assert
        assertThat(types).containsExactly("*");
    }

    @Nested
    class ProcessEarlyExitTests {

        @Test
        void shouldClaimNothingWhenAnnotationTypeNotFound() {

            // Arrange
            given(processingEnv.getElementUtils()).willReturn(elementUtils);
            given(elementUtils.getTypeElement(ANNOTATION_TYPE)).willReturn(null);

            // Act
            final boolean result = processor.process(Set.of(), roundEnv);

            // Assert
            assertThat(result).isFalse();
            then(roundEnv).should(never()).getElementsAnnotatedWith(any(TypeElement.class));
        }

        @Test
        void shouldReportErrorWhenAppliedToNonType() {

            // Arrange
            given(processingEnv.getElementUtils()).willReturn(elementUtils);
            final Messager messager = mock(Messager.class);
            given(processingEnv.getMessager()).willReturn(messager);
            given(elementUtils.getTypeElement(ANNOTATION_TYPE)).willReturn(annotationType);
            stubTriggerName();
            final Element nonTypeElement = mock(VariableElement.class);
            willReturn(Set.of(nonTypeElement)).given(roundEnv).getElementsAnnotatedWith(annotationType);

            // Act
            final boolean result = processor.process(Set.of(), roundEnv);

            // Assert
            assertThat(result).isFalse();
            then(messager).should()
                .printMessage(eq(Diagnostic.Kind.ERROR), eq("@GenerateEntity can only be applied" + " to types."),
                    eq(nonTypeElement));
        }

        @Test
        void shouldSkipGeneratedTypes() {

            // Arrange
            given(processingEnv.getElementUtils()).willReturn(elementUtils);
            given(elementUtils.getTypeElement(ANNOTATION_TYPE)).willReturn(annotationType);
            stubTriggerName();
            final TypeElement generatedType = createGeneratedType();
            willReturn(Set.of(generatedType)).given(roundEnv).getElementsAnnotatedWith(annotationType);

            // Act
            final boolean result = processor.process(Set.of(), roundEnv);

            // Assert
            assertThat(result).isFalse();
        }
    }

    @Nested
    class ProcessIdResolutionTests {

        @Test
        void shouldReportErrorWhenInterfaceLacksIdentifiable() {

            // Arrange
            final Messager messager = mock(Messager.class);
            given(processingEnv.getMessager()).willReturn(messager);
            final TypeElement interfaceType = createInterfaceWithoutId();
            stubProcessingRound(interfaceType);

            // Act
            final boolean result = processor.process(Set.of(), roundEnv);

            // Assert
            assertThat(result).isFalse();
            then(messager).should()
                .printMessage(eq(Diagnostic.Kind.ERROR),
                    eq("@GenerateEntity requires the type to"
                        + " have an 'id' field"
                        + " (for classes and records) or implement"
                        + " Identifiable<I> (for interfaces and"
                        + " abstract classes)."),
                    eq(interfaceType));
        }

        @Test
        void shouldReportErrorWhenConcreteClassLacksIdField() {

            // Arrange
            final Messager messager = mock(Messager.class);
            given(processingEnv.getMessager()).willReturn(messager);
            final TypeElement concreteClass = createConcreteClassWithoutIdField();
            stubProcessingRound(concreteClass);

            // Act
            final boolean result = processor.process(Set.of(), roundEnv);

            // Assert
            assertThat(result).isFalse();
            then(messager).should().printMessage(eq(Diagnostic.Kind.ERROR), any(String.class), eq(concreteClass));
        }

        @Test
        void shouldReportErrorWhenRecordLacksIdComponent() {

            // Arrange
            final Messager messager = mock(Messager.class);
            given(processingEnv.getMessager()).willReturn(messager);
            final TypeElement record = createRecordWithoutIdComponent();
            stubProcessingRound(record);

            // Act
            final boolean result = processor.process(Set.of(), roundEnv);

            // Assert
            assertThat(result).isFalse();
            then(messager).should().printMessage(eq(Diagnostic.Kind.ERROR), any(String.class), eq(record));
        }
    }

    @Nested
    class ProcessEntityGenerationTests {

        @Test
        void shouldGenerateEntityForInterface() throws IOException {

            // Arrange
            final Filer filer = mock(Filer.class);
            given(processingEnv.getFiler()).willReturn(filer);
            stubFilerForSuccessfulWrite(filer);
            final TypeElement interfaceType = createInterfaceWithIdGetter();
            stubProcessingRound(interfaceType);

            // Act
            final boolean result = processor.process(Set.of(), roundEnv);

            // Assert
            assertThat(result).isFalse();
            then(filer).should().createSourceFile(eq(GENERATED_ENTITY_NAME), any(Element[].class));
        }

        @Test
        void shouldGenerateEntityForAbstractClass() throws IOException {

            // Arrange
            final Filer filer = mock(Filer.class);
            given(processingEnv.getFiler()).willReturn(filer);
            stubFilerForSuccessfulWrite(filer);
            final TypeElement abstractClass = createAbstractClassWithIdGetter();
            stubProcessingRound(abstractClass);

            // Act
            final boolean result = processor.process(Set.of(), roundEnv);

            // Assert
            assertThat(result).isFalse();
            then(filer).should().createSourceFile(eq(GENERATED_ENTITY_NAME), any(Element[].class));
        }

        @Test
        void shouldGenerateEntityForConcreteClass() throws IOException {

            // Arrange
            final Filer filer = mock(Filer.class);
            given(processingEnv.getFiler()).willReturn(filer);
            stubFilerForSuccessfulWrite(filer);
            final TypeElement concreteClass = createConcreteClassWithIdField();
            stubProcessingRound(concreteClass);

            // Act
            final boolean result = processor.process(Set.of(), roundEnv);

            // Assert
            assertThat(result).isFalse();
            then(filer).should().createSourceFile(eq(GENERATED_ENTITY_NAME), any(Element[].class));
        }

        @Test
        void shouldGenerateEntityForRecord() throws IOException {

            // Arrange
            final Filer filer = mock(Filer.class);
            given(processingEnv.getFiler()).willReturn(filer);
            stubFilerForSuccessfulWrite(filer);
            final TypeElement record = createRecordWithIdComponent();
            stubProcessingRound(record);

            // Act
            final boolean result = processor.process(Set.of(), roundEnv);

            // Assert
            assertThat(result).isFalse();
            then(filer).should().createSourceFile(eq(GENERATED_ENTITY_NAME), any(Element[].class));
        }

        @Test
        void shouldReportErrorWhenWritingFails() throws IOException {

            // Arrange
            final Filer filer = mock(Filer.class);
            given(processingEnv.getFiler()).willReturn(filer);
            final Messager messager = mock(Messager.class);
            given(processingEnv.getMessager()).willReturn(messager);
            final TypeElement interfaceType = createInterfaceWithIdGetter();
            stubProcessingRound(interfaceType);
            willThrow(new IOException("disk full")).given(filer).createSourceFile(any(), any(Element[].class));

            // Act
            final boolean result = processor.process(Set.of(), roundEnv);

            // Assert
            assertThat(result).isFalse();
            then(messager).should()
                .printMessage(eq(Diagnostic.Kind.ERROR), eq("Failed to generate: disk full"), eq(interfaceType));
        }
    }
}
