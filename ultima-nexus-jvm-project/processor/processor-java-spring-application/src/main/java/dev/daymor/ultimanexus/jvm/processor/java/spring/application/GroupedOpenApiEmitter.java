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

import java.util.Set;
import java.util.TreeSet;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiInfoConfig;

/**
 * Emits a {@code @Configuration} class carrying one
 * {@code @Bean GroupedOpenApi} per distinct API major version
 * declared across the application's entities. The generated config
 * is dropped beside the {@code @SpringBootApplication} class and
 * Spring picks it up automatically via component scanning.
 *
 * <p>
 * The emitter is short-circuited when the application declares zero
 * or one distinct version — a single-version application does not
 * benefit from grouping (springdoc serves the whole spec under
 * {@code /v3/api-docs}). When two or more versions are declared,
 * grouping is required so each version is served at
 * {@code /v3/api-docs/<group>} (where {@code <group>} is
 * {@code v1}, {@code v2}, ...).
 * </p>
 *
 * <p>
 * The per-group {@code pathsToMatch} expression follows the
 * framework's URL versioning convention: version 1 lives at
 * {@code /**} (un-prefixed); versions {@code 2+} live under
 * {@code /v{N}/**}. This matches the request paths produced when the
 * application uses the
 * {@link ApiInfoConfig.Metadata#STRATEGY_URL URL} strategy and
 * Spring's native path-segment resolver carries the version in the
 * first path segment. The {@code HEADER}, {@code PARAM}, and
 * {@code MEDIA_TYPE} strategies all share the same URL space — for
 * those strategies the per-group spec serves a superset of paths
 * that further negotiate by header / param / media-type at runtime;
 * clients still get one URL per version via the grouped endpoint.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class GroupedOpenApiEmitter {

    /** Spring's {@code org.springframework.context.annotation} package. */
    private static final String SPRING_CONTEXT_ANNOTATION = "org.springframework.context.annotation";

    /** Springdoc's {@code GroupedOpenApi} class. */
    private static final ClassName GROUPED_OPEN_API = ClassName.get("org.springdoc.core.models", "GroupedOpenApi");

    /** Spring's {@code @Configuration}. */
    private static final ClassName CONFIGURATION = ClassName.get(SPRING_CONTEXT_ANNOTATION, "Configuration");

    /** Spring's {@code @Bean}. */
    private static final ClassName BEAN = ClassName.get(SPRING_CONTEXT_ANNOTATION, "Bean");

    /** Spring Boot's {@code @ConditionalOnClass}. */
    private static final ClassName CONDITIONAL_ON_CLASS
        = ClassName.get("org.springframework.boot.autoconfigure.condition", "ConditionalOnClass");

    /** Generated configuration class simple name. */
    private static final String CLASS_NAME = "GroupedOpenApiConfig";

    /** {@code proxyBeanMethods} attribute on {@code @Configuration}. */
    private static final String PROXY_BEAN_METHODS = "proxyBeanMethods";

    /** {@code @ConditionalOnClass.value} attribute. */
    private static final String VALUE = "value";

    /** Path-suffix for version-prefixed URL groups (e.g. {@code /v2/**}). */
    private static final String PATH_GLOB = "/**";

    /** {@code GroupedOpenApi.builder()} factory method name. */
    private static final String BUILDER_METHOD = "builder";

    /** Minimum number of declared versions that warrants emitting per-version groups. */
    private static final int MIN_VERSIONS_FOR_GROUPS = 2;

    /** The framework's default API version (un-prefixed URL). */
    private static final int UNPREFIXED_VERSION = 1;

    private GroupedOpenApiEmitter() {

        // Not instantiable
    }

    /**
     * Returns the generated configuration {@link JavaFile} when
     * the supplied version set contains two or more entries;
     * returns {@code null} otherwise.
     *
     * @param  packageName   the package to place the generated
     *                       configuration class in (same as the
     *                       application class).
     * @param  processorName the canonical name of the invoking
     *                       processor (for {@code @Generated}).
     * @param  versions      the distinct API major versions
     *                       declared across the application's
     *                       entities; the framework collects this
     *                       from each entity's
     *                       {@code @ApiMeta(version=N)}.
     * @return               the generated {@link JavaFile}, or
     *                       {@code null} when no grouping is
     *                       required.
     */
    public static @Nullable
        JavaFile emit(final String packageName, final String processorName, final Set<Integer> versions) {

        if (versions.size() < MIN_VERSIONS_FOR_GROUPS) {

            return null;
        }
        final Set<Integer> sorted = new TreeSet<>(versions);
        final TypeSpec.Builder builder = TypeSpec.classBuilder(CLASS_NAME)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(CONFIGURATION).addMember(PROXY_BEAN_METHODS, "$L", false).build())
            .addAnnotation(
                AnnotationSpec.builder(CONDITIONAL_ON_CLASS).addMember(VALUE, "$T.class", GROUPED_OPEN_API).build())
            .addAnnotation(
                AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember(VALUE, "$S", processorName).build())
            .addMethod(MethodSpec.constructorBuilder()
                .addModifiers(Modifier.PRIVATE)
                // Not instantiable
                .build());

        for (final Integer version: sorted) {

            builder.addMethod(versionGroupBean(version));
        }
        return JavaFile.builder(packageName, builder.build()).indent("    ").skipJavaLangImports(true).build();
    }

    private static MethodSpec versionGroupBean(final int version) {

        final String groupName = "v" + version;
        final String pathsToMatch = pathsToMatch(version);
        return MethodSpec.methodBuilder("openApiGroup" + groupName)
            .addAnnotation(BEAN)
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .returns(GROUPED_OPEN_API)
            .addStatement("return $T.$N().group($S).pathsToMatch($S).displayName($S).build()", GROUPED_OPEN_API,
                BUILDER_METHOD, groupName, pathsToMatch, "API " + groupName)
            .build();
    }

    private static String pathsToMatch(final int version) {

        if (version == UNPREFIXED_VERSION) {

            return PATH_GLOB;
        }
        return "/v" + version + PATH_GLOB;
    }
}
