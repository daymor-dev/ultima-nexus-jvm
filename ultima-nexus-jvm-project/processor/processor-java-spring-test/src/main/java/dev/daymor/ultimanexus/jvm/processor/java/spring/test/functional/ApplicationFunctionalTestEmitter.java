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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.List;
import java.util.Map;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.java.spring.test.EmitterSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SecurityRolesResolver;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SuiteWebStack;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TenantResolverOption;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TokenTenantClaims;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Emits {@code {App}ActuatorFT} — a single application-scoped
 * {@code @SpringBootTest} (RANDOM_PORT) functional test that exercises
 * the Spring Boot Actuator {@code /actuator/health} and
 * {@code /actuator/info} endpoints once per application.
 *
 * <p>
 * Unlike the per-entity functional tests, the actuator endpoints are
 * global: there is no entity-level trigger and asserting them once per
 * entity would re-test the same endpoint N times. The application class
 * carrying {@code @GenerateApplication} is therefore the natural — and
 * only — home for this suite.
 * </p>
 *
 * <p>
 * The generated test implements {@code FTActuatorHealthTest} and
 * {@code FTActuatorInfoTest}. Both suites stand down gracefully when the
 * application does not expose the relevant endpoint or detail level
 * (probe-and-skip), so an application that opts out of actuator
 * exposure is not penalised. The expected {@code /actuator/info}
 * metadata is sourced from {@code @ApiInfo} on the application class —
 * the single declaration of the application's identity — so the assert
 * targets agree with the configured {@code info.app.*} properties.
 * </p>
 *
 * <p>
 * The suite reads global endpoints and no rows, so it injects no store bean and empties nothing: it runs
 * alike in an application persisting through JPA, JDBC, jOOQ or no database at all.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ApplicationFunctionalTestEmitter {

    /** Suffix of the generated actuator FT class. */
    private static final String ACTUATOR_FT_SUFFIX = "ActuatorFT";

    /** FQN of the {@code @ApiInfo} annotation that declares the application's identity. */
    private static final String API_INFO_FQN = "dev.daymor.ultimanexus.jvm.annotation.ApiInfo";

    /** {@code @ApiInfo.title} attribute name — mapped to the {@code info.app.name} metadata key. */
    private static final String API_INFO_TITLE = "title";

    /** {@code info.app.name} metadata key. */
    private static final String META_NAME = "name";

    /**
     * Shared token for the {@code @ApiInfo.version} attribute name and the
     * {@code info.app.version} metadata key — the two coincide.
     */
    private static final String VERSION = "version";

    /**
     * Shared token for the {@code @ApiInfo.description} attribute name and the
     * {@code info.app.description} metadata key — the two coincide.
     */
    private static final String DESCRIPTION = "description";

    /** Path of the actuator health endpoint. */
    private static final String HEALTH_PATH = "/actuator/health";

    /** Path of the actuator info endpoint. */
    private static final String INFO_PATH = "/actuator/info";

    /** Base path supplied to {@code FTTestBase} — unused by the actuator suites. */
    private static final String ACTUATOR_BASE_PATH = "/actuator";

    /** Path springdoc serves the OpenAPI JSON spec on. */
    private static final String OPENAPI_SPEC_PATH = "/v3/api-docs";

    /** Classpath probe FQN — the OpenAPI spec FT interface is present only when the OpenAPI starter is. */
    private static final String OPENAPI_SPEC_FT_FQN = SpringTestClassNames.FT_OPENAPI_SPEC_TEST.canonicalName();

    private ApplicationFunctionalTestEmitter() {

        // Not instantiable
    }

    /**
     * Emits the application-scoped actuator functional test.
     *
     * @param  appType       the application type element carrying
     *                       {@code @GenerateApplication}
     * @param  stack         the web stack the application is served on
     * @param  processorName the {@code @Generated} value
     * @param  profile       the resolved test profile
     * @param  environment   the source environment — probes for the
     *                       OpenAPI starter on the test classpath
     * @return               the generated file
     */
    public static JavaFile emit(
        final SourceType appType, final SuiteWebStack stack, final String processorName,
        final GenerateTestsConfig.TestProfileConfig profile, final SourceEnvironment environment) {

        final String packageName = appType.packageName();
        final String className = appType.simpleName() + ACTUATOR_FT_SUFFIX;
        // The chain that one @Secured entity installs covers the whole application, actuator and
        // OpenAPI endpoints included — so this suite must authenticate too, though it asserts no roles.
        final SecurityRolesResolver.SecurityRoles securityRoles = SecurityRolesResolver.resolve(appType,
            List.of(appType), TenantResolverOption.from(environment.options()));

        final TypeSpec.Builder typeBuilder = TypeSpec.classBuilder(className)
            .addJavadoc("Application-scoped global-endpoint functional test for the $L application.\n",
                appType.simpleName())
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(stack.springBootTestOnRandomPort().build())
            .addAnnotation(SpringTestClassNames.AUTO_CONFIGURE_REST_TEST_CLIENT)
            .addAnnotation(SecuredAccessMethods.importAnnotation(securityRoles, "value"))
            .addAnnotation(EmitterSupport.generatedAnnotation(processorName))
            .addSuperinterface(SpringTestClassNames.FT_ACTUATOR_HEALTH_TEST)
            .addSuperinterface(SpringTestClassNames.FT_ACTUATOR_INFO_TEST);

        final boolean openapiOnClasspath = environment.findType(OPENAPI_SPEC_FT_FQN).isPresent();

        if (openapiOnClasspath) {

            typeBuilder.addSuperinterface(SpringTestClassNames.FT_OPENAPI_SPEC_TEST);
        }

        EmitterSupport.applyProfile(typeBuilder, EmitterSupport.TestTier.FUNCTIONAL, profile);

        typeBuilder.addField(autowiredField(SpringTestClassNames.REST_TEST_CLIENT, "client"));

        if (securityRoles.applicationSecured()) {

            typeBuilder.addField(autowiredField(SpringTestClassNames.JWT_TEST_FACTORY, "jwtTestFactory"));
            SecuredAccessMethods.addAuthenticationOnly(typeBuilder, securityRoles);

            TokenTenantClaims.addTokenTenantSource(typeBuilder, securityRoles);
        }

        typeBuilder.addMethod(getClientMethod());
        typeBuilder.addMethod(stringReturningMethod("getBasePath", ACTUATOR_BASE_PATH));
        typeBuilder.addMethod(stringReturningMethod("getHealthCheckPath", HEALTH_PATH));
        typeBuilder.addMethod(stringReturningMethod("getInfoPath", INFO_PATH));
        typeBuilder.addMethod(expectedMetadataMethod(appType));

        if (openapiOnClasspath) {

            typeBuilder.addMethod(stringReturningMethod("getOpenApiSpecPath", OPENAPI_SPEC_PATH));
            typeBuilder.addMethod(parseOpenApiSpecMethod());
        }

        return JavaFile.builder(packageName, typeBuilder.build())
            .indent(EmitterSupport.INDENT)
            .skipJavaLangImports(true)
            .build();
    }

    private static MethodSpec parseOpenApiSpecMethod() {

        return MethodSpec.methodBuilder("parseOpenApiSpec")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringTestClassNames.SWAGGER_OPEN_API)
            .addStatement(
                "final String spec = requestClient().get().uri(getOpenApiSpecPath()).exchange().expectStatus()"
                    + ".isOk().expectBody(String.class).returnResult().getResponseBody()")
            .addStatement("return $T.parse(spec)", SpringTestClassNames.FT_OPENAPI_SPECS)
            .build();
    }

    private static FieldSpec autowiredField(final ClassName type, final String name) {

        return FieldSpec.builder(type, name, Modifier.PRIVATE).addAnnotation(SpringTestClassNames.AUTOWIRED).build();
    }

    private static MethodSpec getClientMethod() {

        return MethodSpec.methodBuilder("getClient")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringTestClassNames.HTTP_TEST_CLIENT)
            .addStatement("return $T.of(client)", SpringTestClassNames.HTTP_TEST_CLIENTS)
            .build();
    }

    private static MethodSpec stringReturningMethod(final String name, final String value) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return $S", value)
            .build();
    }

    private static MethodSpec expectedMetadataMethod(final SourceType appType) {

        final String title = readApiInfo(appType, API_INFO_TITLE);
        final String version = readApiInfo(appType, VERSION);
        final String description = readApiInfo(appType, DESCRIPTION);

        final ParameterizedTypeName mapOfString = ParameterizedTypeName.get(ClassName.get(Map.class),
            ClassName.get(String.class), ClassName.get(String.class));

        final CodeBlock.Builder mapLiteral = CodeBlock.builder().add("return $T.of(", Map.class);
        appendEntry(mapLiteral, META_NAME, title, true);
        appendEntry(mapLiteral, VERSION, version, false);
        appendEntry(mapLiteral, DESCRIPTION, description, false);
        mapLiteral.add(")");

        return MethodSpec.methodBuilder("getExpectedApplicationMetadata")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(mapOfString)
            .addStatement("$L", mapLiteral.build())
            .build();
    }

    private static
        void appendEntry(final CodeBlock.Builder builder, final String key, final String value, final boolean first) {

        if (!first) {

            builder.add(", ");
        }
        builder.add("$S, $S", key, value);
    }

    private static String readApiInfo(final SourceType appType, final String attribute) {

        return appType.annotation(API_INFO_FQN).flatMap(info -> info.stringValue(attribute)).orElse("");
    }
}
