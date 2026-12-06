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
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.EmitterSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SecurityRolesResolver;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SuiteWebStack;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TokenTenantClaims;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional.SecuredAccessMethods;

/**
 * Emits the functional tests of a declared {@code @GeneratePage}: the htmx page
 * requested from the running application, and the Vaadin page rendered
 * browserless.
 *
 * <p>
 * A declared page binds to no entity, so it has none of the suites an entity's
 * CRUD surface drives. What it can prove is that it renders what it declares on
 * every backend the declaration targets: {@code {Page}FrontendFT} requests the
 * htmx route and asserts the document title, every text block and one section
 * per embedded entity; {@code {Page}FrontendRenderFT} navigates to the Vaadin
 * view and asserts the page title the router records and every text block.
 * </p>
 *
 * <p>
 * The test context is given the Postgres container only when the application
 * keeps a relational store: a static page in an application with no persistence
 * of its own has no datasource to connect, and a dashboard reads its embedded
 * entities from the store.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile htmx = PageFunctionalTestEmitter.emitHtmx(page, processorName, profile, roles);
 *
 * JavaFile vaadin = PageFunctionalTestEmitter.emitVaadinRender(page, processorName, profile);
 * }
 *
 * @author Malcolm Rozé
 * @see    PageTestTarget
 * @since  0.9.0
 */
public final class PageFunctionalTestEmitter {

    /** The htmx page test class-name suffix. */
    private static final String HTMX_SUFFIX = "FrontendFT";

    /** The Vaadin page render test class-name suffix. */
    private static final String RENDER_SUFFIX = "FrontendRenderFT";

    /** The {@code value} annotation-member name. */
    private static final String VALUE = FrontendTestClassNames.VALUE_MEMBER;

    /** The autowired test-client field name. */
    private static final String CLIENT_FIELD = "client";

    /** The generated view's navigation expression. */
    private static final String NAVIGATE = "navigate($T.class)";

    /** A single string-literal placeholder. */
    private static final String STRING = "$S";

    /** A return-the-literal statement template. */
    private static final String RETURN_LITERAL = "return $L";

    private PageFunctionalTestEmitter() {

        // Not instantiable
    }

    /**
     * Emits the htmx page functional test, or {@code null} when the page does not
     * target the htmx backend.
     *
     * {@snippet :
     *
     * JavaFile file = PageFunctionalTestEmitter.emitHtmx(page, processorName, profile, roles);
     * }
     *
     * @param  page          the declared page
     * @param  processorName the {@code @Generated} value
     * @param  profile       the resolved test profile
     * @param  roles         the resolved roles, carrying whether the application
     *                       is secured so every request must carry a token
     * @return               the generated file, or {@code null} when the page has
     *                       no htmx rendering
     */
    public static @Nullable JavaFile emitHtmx(
        final PageTestTarget page, final String processorName, final GenerateTestsConfig.TestProfileConfig profile,
        final SecurityRolesResolver.SecurityRoles roles) {

        if (!page.directive().emitsFor(FrontendViewModel.HTMX)) {

            return null;
        }
        final TypeSpec.Builder type = TypeSpec.classBuilder(page.simpleName() + HTMX_SUFFIX)
            .addJavadoc("htmx functional test for the declared {@code $L} page.\n", page.simpleName())
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(SuiteWebStack.servingViews().springBootTestOnRandomPort().build())
            .addAnnotation(SpringTestClassNames.AUTO_CONFIGURE_REST_TEST_CLIENT)
            .addAnnotation(EmitterSupport.generatedAnnotation(processorName))
            .addSuperinterface(FrontendTestClassNames.FT_PAGE_HTMX_TEST);

        if (page.needsDatabase() || roles.applicationSecured()) {

            type.addAnnotation(SecuredAccessMethods.importAnnotation(roles, VALUE));
        }
        EmitterSupport.applyProfile(type, EmitterSupport.TestTier.FUNCTIONAL, profile);
        type.addField(autowired(SpringTestClassNames.REST_TEST_CLIENT, CLIENT_FIELD));

        if (roles.applicationSecured()) {

            type.addField(autowired(SpringTestClassNames.JWT_TEST_FACTORY, "jwtTestFactory"));
            SecuredAccessMethods.addAuthenticationOnly(type, roles);

            TokenTenantClaims.addTokenTenantSource(type, roles);
        } else {

            type.addAnnotation(SecuredAccessMethods.chainDisabledPropertySource());
        }
        type.addMethod(override("getClient", SpringTestClassNames.HTTP_TEST_CLIENT,
            CodeBlock.of("return $T.of($N)", SpringTestClassNames.HTTP_TEST_CLIENTS, CLIENT_FIELD)));
        type.addMethod(stringOverride("getBasePath", page.htmxPath()));
        type.addMethod(stringOverride("getPageTitle", page.directive().title()));
        type.addMethod(
            override("getPageTexts", ParameterizedTypeName.get(ClassName.get(List.class), ClassName.get(String.class)),
                CodeBlock.of(RETURN_LITERAL, textsLiteral(page))));
        type.addMethod(override("getEmbeddedEntityCount", TypeName.INT,
            CodeBlock.of(RETURN_LITERAL, page.directive().entityRefs().size())));
        return file(page, type.build());
    }

    /**
     * Emits the Vaadin browserless page render test, or {@code null} when the
     * page does not target the Vaadin backend.
     *
     * {@snippet :
     *
     * JavaFile file = PageFunctionalTestEmitter.emitVaadinRender(page, processorName, profile);
     * }
     *
     * @param  page          the declared page
     * @param  processorName the {@code @Generated} value
     * @param  profile       the resolved test profile
     * @return               the generated file, or {@code null} when the page has
     *                       no Vaadin rendering
     */
    public static @Nullable JavaFile emitVaadinRender(
        final PageTestTarget page, final String processorName, final GenerateTestsConfig.TestProfileConfig profile) {

        if (!page.directive().emitsFor(FrontendViewModel.VAADIN)) {

            return null;
        }
        final TypeSpec.Builder type = TypeSpec.classBuilder(page.simpleName() + RENDER_SUFFIX)
            .addJavadoc("Vaadin browserless render test for the declared {@code $L} page.\n", page.simpleName())
            .addModifiers(Modifier.FINAL)
            .superclass(FrontendTestClassNames.SPRING_BROWSERLESS_TEST)
            .addAnnotation(SuiteWebStack.servingViews().springBootTest().build())
            .addAnnotation(EmitterSupport.generatedAnnotation(processorName));

        if (page.needsDatabase()) {

            type.addAnnotation(AnnotationSpec.builder(SpringTestClassNames.SPRING_IMPORT)
                .addMember(VALUE, "$T.class", SpringTestClassNames.POSTGRES_CONTAINER_TEST_CONFIG)
                .build());
        }
        EmitterSupport.applyProfile(type, EmitterSupport.TestTier.FUNCTIONAL, profile);
        type.addMethod(titleMethod(page));

        if (!page.texts().isEmpty()) {

            type.addMethod(contentMethod(page));
        }
        return file(page, type.build());
    }

    private static MethodSpec titleMethod(final PageTestTarget page) {

        return testMethod("shouldRecordDeclaredTitleWhenNavigatingToThePage",
            "The Vaadin page records its declared title")
            .addStatement(NAVIGATE, page.viewType())
            .addStatement("$T.assertThat($T.getCurrent().getInternals().getTitle()).isEqualTo($S)",
                FrontendTestClassNames.ASSERTIONS, FrontendTestClassNames.VAADIN_UI, page.directive().title())
            .build();
    }

    private static MethodSpec contentMethod(final PageTestTarget page) {

        return testMethod("shouldRenderDeclaredContentWhenNavigatingToThePage",
            "The Vaadin page renders every declared content block")
            .addStatement("$T.assertThat(" + NAVIGATE + ".getElement().getTextRecursively()).contains($L)",
                FrontendTestClassNames.ASSERTIONS, page.viewType(), textArguments(page))
            .build();
    }

    private static MethodSpec.Builder testMethod(final String name, final String displayName) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(FrontendTestClassNames.TEST)
            .addAnnotation(AnnotationSpec.builder(FrontendTestClassNames.DISPLAY_NAME)
                .addMember(VALUE, STRING, displayName)
                .build())
            .addModifiers(Modifier.FINAL)
            .returns(void.class);
    }

    private static CodeBlock textsLiteral(final PageTestTarget page) {

        return CodeBlock.of("$T.of($L)", List.class, textArguments(page));
    }

    private static CodeBlock textArguments(final PageTestTarget page) {

        return CodeBlock.join(page.texts().stream().map(text -> CodeBlock.of(STRING, text)).toList(), ", ");
    }

    private static FieldSpec autowired(final ClassName fieldType, final String name) {

        return FieldSpec.builder(fieldType, name, Modifier.PRIVATE)
            .addAnnotation(SpringTestClassNames.AUTOWIRED)
            .build();
    }

    private static MethodSpec stringOverride(final String name, final String value) {

        return override(name, ClassName.get(String.class), CodeBlock.of("return " + STRING, value));
    }

    private static MethodSpec override(final String name, final TypeName returnType, final CodeBlock statement) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addStatement(statement)
            .build();
    }

    private static JavaFile file(final PageTestTarget page, final TypeSpec type) {

        return JavaFile.builder(page.packageName(), type)
            .indent(EmitterSupport.INDENT)
            .skipJavaLangImports(true)
            .build();
    }
}
