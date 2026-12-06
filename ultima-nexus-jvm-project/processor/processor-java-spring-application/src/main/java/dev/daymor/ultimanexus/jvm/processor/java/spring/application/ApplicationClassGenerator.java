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

package dev.daymor.ultimanexus.jvm.processor.java.spring.application;

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiInfoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiSecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.OpenApiDefinitionEmitter;
import dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.SecuritySchemeEmitter;

/**
 * Generates a {@code @SpringBootApplication} main class.
 *
 * <p>
 * The generated class follows the same pattern as the example
 * application: a {@code final} class with a private constructor
 * and a {@code public static void main(String[])} method that
 * delegates to {@code SpringApplication.run(...)}.
 * </p>
 *
 * <p>
 * The class names no exception handler. The problem-detail handler is registered by the stack's own
 * auto-configuration, the Spring MVC one or the WebFlux one according to what is on the classpath, so the same
 * generated class is correct on a servlet and on a reactive application. (It used to import the MVC handler, which
 * does not exist on a reactive classpath.)
 * </p>
 *
 * <p>
 * JPA auditing ({@code @EnableJpaAuditing}) is intentionally
 * <b>not</b> emitted here. It is provided by the
 * {@code configuration-spring-jpa-auditing} auto-configuration
 * module bundled with the predefined Ultima Nexus starter, which
 * activates conditionally on Spring Data JPA and a JPA
 * entity-manager factory, and backs off if the
 * application supplies its own {@code AuditingHandler}.
 * </p>
 *
 * {@snippet :
 *
 * ApplicationClassGenerator gen = new ApplicationClassGenerator("com.example", "MyAppApplication", "proc.Name");
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ApplicationClassGenerator {

    /** Annotation member name for "value". */
    private static final String VALUE = "value";

    /** {@code @SpringBootApplication} annotation. */
    private static final ClassName SPRING_BOOT_APPLICATION
        = ClassName.get("org.springframework.boot.autoconfigure", "SpringBootApplication");

    /** {@code SpringApplication} class. */
    private static final ClassName SPRING_APPLICATION = ClassName.get("org.springframework.boot", "SpringApplication");

    /**
     * The package name for the generated class.
     */
    private final String packageName;

    /**
     * The simple class name for the generated application.
     */
    private final String className;

    /**
     * The canonical name of the invoking processor.
     */
    private final String processorName;

    /**
     * The resolved API info config — drives {@code @OpenAPIDefinition}
     * emission when {@link ApiInfoConfig#enabled()} is {@code true}.
     */
    private final ApiInfoConfig apiInfo;

    /**
     * The resolved API security config — drives
     * {@code @SecurityScheme} emission when
     * {@link ApiSecurityConfig#enabled()} is {@code true}.
     */
    private final ApiSecurityConfig apiSecurity;

    /**
     * Creates a new application class generator with no
     * {@code @ApiInfo} or {@code @ApiSecurity} metadata.
     *
     * {@snippet :
     *
     * ApplicationClassGenerator gen = new ApplicationClassGenerator("com.example", "MyApp", "proc.Name");
     * }
     *
     * @param packageName   the package name
     * @param className     the simple class name
     * @param processorName the canonical processor name for
     *                      {@code @Generated}
     */
    public ApplicationClassGenerator(final String packageName, final String className, final String processorName) {

        this(packageName, className, processorName, ApiInfoConfig.disabled(), ApiSecurityConfig.disabled());
    }

    /**
     * Creates a new application class generator with explicit
     * resolved {@link ApiInfoConfig} and {@link ApiSecurityConfig}.
     * When {@code apiInfo} is enabled, the generated class carries
     * a Swagger {@code @OpenAPIDefinition} annotation populated
     * from the config. When {@code apiSecurity} is enabled, the
     * class also carries one {@code @SecurityScheme} annotation
     * per declared scheme so {@code springdoc-openapi} advertises
     * them under {@code components.securitySchemes} in the
     * generated spec.
     *
     * @param packageName   the package name
     * @param className     the simple class name
     * @param processorName the canonical processor name for
     *                      {@code @Generated}
     * @param apiInfo       the resolved API info config (use
     *                      {@link ApiInfoConfig#disabled()} when
     *                      no {@code @ApiInfo} was supplied)
     * @param apiSecurity   the resolved API security config (use
     *                      {@link ApiSecurityConfig#disabled()}
     *                      when no {@code @ApiSecurity} was
     *                      supplied)
     */
    public ApplicationClassGenerator(
        final String packageName, final String className, final String processorName, final ApiInfoConfig apiInfo,
        final ApiSecurityConfig apiSecurity) {

        this.packageName = packageName;
        this.className = className;
        this.processorName = processorName;
        this.apiInfo = apiInfo;
        this.apiSecurity = apiSecurity;
    }

    /**
     * Generates the Spring Boot application class as a
     * {@link JavaFile}.
     *
     * {@snippet :
     * JavaFile file = gen.generate();
     * file.writeTo(filer);
     * }
     *
     * @return the generated Java file
     */
    public JavaFile generate() {

        final ClassName appType = ClassName.get(packageName, className);

        final TypeSpec.Builder builder = TypeSpec.classBuilder(className)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(SPRING_BOOT_APPLICATION)
            .addAnnotation(
                AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember(VALUE, "$S", processorName).build());

        final @Nullable AnnotationSpec apiInfoAnnotation = OpenApiDefinitionEmitter.build(apiInfo);

        if (apiInfoAnnotation != null) {

            builder.addAnnotation(apiInfoAnnotation);
        }

        for (final AnnotationSpec securityScheme: securitySchemeAnnotations()) {

            builder.addAnnotation(securityScheme);
        }

        builder.addMethod(MethodSpec.constructorBuilder().addModifiers(Modifier.PRIVATE).build());

        builder.addMethod(MethodSpec.methodBuilder("main")
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .returns(void.class)
            .addParameter(String[].class, "args", Modifier.FINAL)
            .addStatement("$T.run($T.class, args)", SPRING_APPLICATION, appType)
            .build());

        return JavaFile.builder(packageName, builder.build()).indent("    ").skipJavaLangImports(true).build();
    }

    private List<AnnotationSpec> securitySchemeAnnotations() {

        return SecuritySchemeEmitter.build(apiSecurity);
    }
}
