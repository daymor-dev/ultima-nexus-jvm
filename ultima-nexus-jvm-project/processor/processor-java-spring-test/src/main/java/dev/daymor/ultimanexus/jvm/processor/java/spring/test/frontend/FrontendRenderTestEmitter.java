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

import java.util.List;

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
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SuiteWebStack;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TenantTestBinding;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Emits the generated Vaadin frontend-render test.
 *
 * <p>
 * This is the presentation half of the generated frontend tests for the Vaadin
 * backend: it navigates to the generated list view through Vaadin's browserless
 * UI-unit harness and asserts the view renders, running the real
 * server-side view code in the same JVM without a browser. It is emitted only when
 * the entity selected the Vaadin backend — the htmx presentation is proven by the
 * full-stack test's server-rendered-HTML assertion, which needs no browserless
 * counterpart.
 * </p>
 *
 * <p>
 * The list-view assertion is omitted when an application view claims the list
 * route. Such a view replaces the generated one, which then stays unregistered and
 * unreachable, so asserting it renders would test a page the application does not
 * serve. The form view keeps its assertion: overriding the list page leaves the
 * generated form untouched.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FrontendRenderTestEmitter {

    /** The render test class-name suffix — ends in {@code FT} so it runs in the functional tier. */
    private static final String SUFFIX = "FrontendRenderFT";

    /** The Vaadin button, present on both views whether or not the table holds rows. */
    private static final ClassName VAADIN_BUTTON = ClassName.get("com.vaadin.flow.component.button", "Button");

    /** AssertJ entry point. */
    private static final ClassName ASSERTIONS = FrontendTestClassNames.ASSERTIONS;

    /** JUnit test annotation. */
    private static final ClassName TEST = FrontendTestClassNames.TEST;

    /** The {@code value} annotation-member name. */
    private static final String VALUE = FrontendTestClassNames.VALUE_MEMBER;

    /** Navigate-to-view statement template. */
    private static final String NAVIGATE = "navigate($T.class)";

    /** Non-empty component-present assertion template. */
    private static final String ASSERT_PRESENT = "$T.assertThat(find($T.class).all()).isNotEmpty()";

    private FrontendRenderTestEmitter() {

        // Not instantiable
    }

    /**
     * Emits the Vaadin render test, or {@code null} when the entity requests no
     * frontend or did not select the Vaadin backend.
     *
     * @param  metadata      the entity metadata
     * @param  view          the resolved neutral view model
     * @param  processorName the {@code @Generated} value
     * @param  profile       the resolved test profile
     * @param  roundTypes    the application types of the current round, scanned for a
     *                       hand-written view claiming the generated list route
     * @return               the generated file, or {@code null} when no Vaadin render
     *                       test applies
     */
    public static @Nullable JavaFile emit(
        final EntityMetadata metadata, final FrontendViewModel view, final String processorName,
        final GenerateTestsConfig.TestProfileConfig profile, final List<? extends SourceType> roundTypes) {

        if (view == null || !view.rendersFor(FrontendViewModel.VAADIN) || view.clientBound()) {

            return null;
        }
        final ClassName entityType = metadata.entityTypeName();
        final String className = metadata.entitySimpleName() + SUFFIX;
        final ClassName listView = ClassName.get(metadata.packageName() + FrontendTestClassNames.FRONTEND_SUBPACKAGE,
            metadata.entitySimpleName() + FrontendTestClassNames.LIST_VIEW_SUFFIX);
        final ClassName formView = ClassName.get(metadata.packageName() + FrontendTestClassNames.FRONTEND_SUBPACKAGE,
            metadata.entitySimpleName() + FrontendTestClassNames.FORM_VIEW_SUFFIX);

        final TypeSpec.Builder typeBuilder = TypeSpec.classBuilder(className)
            .addJavadoc("Vaadin browserless render test for {@link $T}.\n", entityType)
            .addModifiers(Modifier.FINAL)
            .superclass(FrontendTestClassNames.SPRING_BROWSERLESS_TEST)
            .addAnnotation(SuiteWebStack.servingViews().springBootTest().build())
            .addAnnotation(AnnotationSpec.builder(SpringTestClassNames.SPRING_IMPORT)
                .addMember(VALUE, "$T.class", SpringTestClassNames.POSTGRES_CONTAINER_TEST_CONFIG)
                .build())
            .addAnnotation(EmitterSupport.generatedAnnotation(processorName));

        EmitterSupport.applyProfile(typeBuilder, EmitterSupport.TestTier.FUNCTIONAL, profile);

        // A browserless view loads its rows through the service on the test thread itself, so a tenant-scoped
        // entity's views read the tenant bound there.
        if (TenantTestBinding.applies(metadata)) {

            TenantTestBinding.addTenantSource(typeBuilder);
            TenantTestBinding.addContextBinding(typeBuilder);
            typeBuilder.addMethod(TenantTestBinding.bindBeforeEach());
        }

        if (!HandWrittenRouteDetector.claimsRoute(roundTypes, view.route())) {

            typeBuilder.addMethod(renderMethod(listView));
        }
        typeBuilder.addMethod(renderFormMethod(formView));

        return JavaFile.builder(entityType.packageName(), typeBuilder.build())
            .indent(EmitterSupport.INDENT)
            .skipJavaLangImports(true)
            .build();
    }

    // Asserts the list view rendered, not that a grid is on screen. The view hides its grid while
    // the table is empty and shows an empty state instead — deliberately, so a reader does not see
    // a header row above nothing — and the browserless locator only finds visible components. A
    // grid assertion therefore failed on the empty database every generated test starts from, which
    // says nothing about whether the view works. The create control is present either way.
    private static MethodSpec renderMethod(final ClassName listView) {

        return MethodSpec.methodBuilder("shouldRenderListViewWhenNavigatingToIt")
            .addAnnotation(TEST)
            .addAnnotation(AnnotationSpec.builder(FrontendTestClassNames.DISPLAY_NAME)
                .addMember(VALUE, "$S", "The Vaadin list view renders")
                .build())
            .addModifiers(Modifier.FINAL)
            .returns(void.class)
            .addStatement(NAVIGATE, listView)
            .addStatement(ASSERT_PRESENT, ASSERTIONS, VAADIN_BUTTON)
            .build();
    }

    private static MethodSpec renderFormMethod(final ClassName formView) {

        return MethodSpec.methodBuilder("shouldRenderCreateFormWhenNavigatingToFormView")
            .addAnnotation(TEST)
            .addAnnotation(AnnotationSpec.builder(FrontendTestClassNames.DISPLAY_NAME)
                .addMember(VALUE, "$S", "The Vaadin form view renders its save control")
                .build())
            .addModifiers(Modifier.FINAL)
            .returns(void.class)
            .addStatement(NAVIGATE, formView)
            .addStatement(ASSERT_PRESENT, ASSERTIONS, VAADIN_BUTTON)
            .build();
    }
}
