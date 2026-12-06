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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.frontend;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.EmitterSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;

/**
 * Emits the generated frontend-logic unit test.
 *
 * <p>
 * This is the presentation-independent half of the generated frontend tests: it
 * asserts the neutral facts derivable from the view model — the data accessor is a
 * component implementing the framework contract, each selected backend's view
 * carries its derived route, and the unselected backend produced no class — all by
 * reflection, with no Spring context. It is the stable port the render and
 * full-stack tests exercise, and it runs in milliseconds.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FrontendLogicUnitTestEmitter {

    /** The frontend-logic test class-name suffix. */
    private static final String SUFFIX = "FrontendLogicTest";

    /** JUnit test annotation. */
    private static final ClassName TEST = FrontendTestClassNames.TEST;

    /** AssertJ entry point. */
    private static final ClassName ASSERTIONS = FrontendTestClassNames.ASSERTIONS;

    /** The Vaadin route annotation. */
    private static final ClassName ROUTE = FrontendTestClassNames.VAADIN_ROUTE;

    /** The request-mapping annotation. */
    private static final ClassName REQUEST_MAPPING = FrontendTestClassNames.REQUEST_MAPPING;

    /** Assertion template checking a class carries a non-null annotation of a type. */
    private static final String ANNOTATION_PRESENT = "$T.assertThat($T.class.getAnnotation($T.class)).isNotNull()";

    /** Assertion template checking an annotation's {@code value} equals a route. */
    private static final String ROUTE_EQUALS = "$T.assertThat($T.class.getAnnotation($T.class).value()).isEqualTo($S)";

    private FrontendLogicUnitTestEmitter() {

        // Not instantiable
    }

    /**
     * Emits the frontend-logic unit test, or {@code null} when the entity
     * requests no frontend.
     *
     * @param  metadata      the entity metadata
     * @param  view          the resolved neutral view model
     * @param  processorName the {@code @Generated} value
     * @param  profile       the resolved test profile
     * @return               the generated file, or {@code null} when no frontend
     *                       applies
     */
    public static @Nullable JavaFile emit(
        final EntityMetadata metadata, final FrontendViewModel view, final String processorName,
        final GenerateTestsConfig.TestProfileConfig profile) {

        if (view == null) {

            return null;
        }
        final ClassName entityType = metadata.entityTypeName();
        final String className = metadata.entitySimpleName() + SUFFIX;

        final TypeSpec.Builder typeBuilder = TypeSpec.classBuilder(className)
            .addJavadoc("Frontend-logic unit test for {@link $T}.\n", entityType)
            .addModifiers(Modifier.FINAL)
            .addAnnotation(EmitterSupport.generatedAnnotation(processorName));
        EmitterSupport.applyProfile(typeBuilder, EmitterSupport.TestTier.UNIT, profile);

        typeBuilder.addMethod(dataAccessorMethod(metadata));

        if (view.rendersFor(FrontendViewModel.VAADIN)) {

            typeBuilder.addMethod(vaadinRouteMethod(metadata, view));
        } else {

            typeBuilder.addMethod(vaadinAbsentMethod(metadata));
        }

        if (view.rendersFor(FrontendViewModel.HTMX)) {

            typeBuilder.addMethod(htmxMappingMethod(metadata, view));
        } else {

            typeBuilder.addMethod(htmxAbsentMethod(metadata));
        }

        return JavaFile.builder(entityType.packageName(), typeBuilder.build())
            .indent(EmitterSupport.INDENT)
            .skipJavaLangImports(true)
            .build();
    }

    private static MethodSpec dataAccessorMethod(final EntityMetadata metadata) {

        final ClassName accessor = frontendType(metadata, FrontendTestClassNames.DATA_ACCESSOR_SUFFIX);

        return MethodSpec.methodBuilder("shouldGenerateComponentDataAccessorImplementingContract")
            .addAnnotation(TEST)
            .addAnnotation(displayName("The data accessor is a component implementing the framework contract"))
            .addModifiers(Modifier.FINAL)
            .returns(void.class)
            .addStatement(ANNOTATION_PRESENT, ASSERTIONS, accessor, FrontendTestClassNames.SPRING_COMPONENT)
            .addStatement("$T.assertThat($T.class.getInterfaces()).contains($T.class)", ASSERTIONS, accessor,
                FrontendTestClassNames.FRONTEND_DATA_ACCESSOR)
            .build();
    }

    private static MethodSpec vaadinRouteMethod(final EntityMetadata metadata, final FrontendViewModel view) {

        final ClassName listView = frontendType(metadata, FrontendTestClassNames.LIST_VIEW_SUFFIX);
        final ClassName formView = frontendType(metadata, FrontendTestClassNames.FORM_VIEW_SUFFIX);

        return MethodSpec.methodBuilder("shouldMountVaadinViewsAtDerivedRoute")
            .addAnnotation(TEST)
            .addAnnotation(displayName("The Vaadin views mount at the derived route"))
            .addModifiers(Modifier.FINAL)
            .returns(void.class)
            .addStatement(ROUTE_EQUALS, ASSERTIONS, listView, ROUTE, view.route())
            .addStatement(ROUTE_EQUALS, ASSERTIONS, formView, ROUTE, view.formRoute())
            .build();
    }

    private static MethodSpec vaadinAbsentMethod(final EntityMetadata metadata) {

        return absenceMethod("shouldNotGenerateVaadinViewsForUnselectedBackend",
            "No Vaadin views are generated for the unselected backend",
            frontendFqn(metadata, FrontendTestClassNames.LIST_VIEW_SUFFIX));
    }

    private static MethodSpec htmxMappingMethod(final EntityMetadata metadata, final FrontendViewModel view) {

        final ClassName controller = frontendType(metadata, FrontendTestClassNames.HTMX_CONTROLLER_SUFFIX);

        return MethodSpec.methodBuilder("shouldMountHtmxControllerAtUiPath")
            .addAnnotation(TEST)
            .addAnnotation(displayName("The htmx controller mounts under the isolated UI path"))
            .addModifiers(Modifier.FINAL)
            .returns(void.class)
            // Asserts the marker, not @Controller: the marker is what the rendered-failure advice
            // selects on, and being meta-annotated is what makes Spring register the class at all.
            // getAnnotation does not see meta-annotations, so asserting @Controller here failed
            // against a class that is correctly annotated.
            .addStatement(ANNOTATION_PRESENT, ASSERTIONS, controller, FrontendTestClassNames.HTMX_VIEW)
            .addStatement("$T.assertThat($T.class.getAnnotation($T.class).value()).containsExactly($S)", ASSERTIONS,
                controller, REQUEST_MAPPING, view.uiBasePath())
            .build();
    }

    private static MethodSpec htmxAbsentMethod(final EntityMetadata metadata) {

        return absenceMethod("shouldNotGenerateHtmxControllerForUnselectedBackend",
            "No htmx controller is generated for the unselected backend",
            frontendFqn(metadata, FrontendTestClassNames.HTMX_CONTROLLER_SUFFIX));
    }

    private static MethodSpec absenceMethod(final String name, final String displayName, final String absentFqn) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(TEST)
            .addAnnotation(displayName(displayName))
            .addModifiers(Modifier.FINAL)
            .returns(void.class)
            .addStatement("$T.assertThatThrownBy(() -> Class.forName($S)).isInstanceOf(ClassNotFoundException.class)",
                ASSERTIONS, absentFqn)
            .build();
    }

    private static AnnotationSpec displayName(final String value) {

        return AnnotationSpec.builder(FrontendTestClassNames.DISPLAY_NAME)
            .addMember(FrontendTestClassNames.VALUE_MEMBER, "$S", value)
            .build();
    }

    private static ClassName frontendType(final EntityMetadata metadata, final String suffix) {

        return ClassName.get(metadata.packageName() + FrontendTestClassNames.FRONTEND_SUBPACKAGE,
            metadata.entitySimpleName() + suffix);
    }

    private static String frontendFqn(final EntityMetadata metadata, final String suffix) {

        return metadata.packageName()
            + FrontendTestClassNames.FRONTEND_SUBPACKAGE
            + "."
            + metadata.entitySimpleName()
            + suffix;
    }
}
