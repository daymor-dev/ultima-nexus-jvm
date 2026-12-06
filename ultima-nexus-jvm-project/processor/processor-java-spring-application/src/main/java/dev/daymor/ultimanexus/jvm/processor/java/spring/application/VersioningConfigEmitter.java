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
 * Generates a {@code WebMvcConfigurer} {@code @Configuration} that
 * translates the application's {@code @ApiInfo(versioning = ...)}
 * strategy into Spring's native API-version resolver.
 *
 * <p>
 * Emitted only when the application declares a non-default
 * versioning strategy <b>and</b> at least one inner entity opts in
 * to a version greater than 1 — a single-version application using
 * the default {@code URL} strategy needs no configuration, because
 * an unversioned mapping already matches every request. Applications
 * may always override the generated resolver at runtime through the
 * {@code ultima-nexus.api-versioning.*} properties or the standard
 * {@code spring.mvc.apiversion.use.*} properties; the
 * generated bean is the build-time default.
 * </p>
 *
 * <p>
 * The configurer enables {@code detectSupportedVersions(true)} so
 * the versions declared on the generated {@code @RequestMapping}
 * mappings become the supported set automatically; an unknown
 * version then yields {@code 400 Bad Request} rather than a silent
 * mismatch.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class VersioningConfigEmitter {

    /** Simple class name of the generated configuration. */
    static final String CONFIG_CLASS_NAME = "ApiVersioningConfiguration";

    /** Baseline (unversioned) API version — entities above it carry a native {@code version} constraint. */
    private static final int BASELINE_VERSION = 1;

    /** Spring MVC's {@code config.annotation} package. */
    private static final String MVC_CONFIG_ANNOTATION = "org.springframework.web.servlet.config.annotation";

    /** {@code @Configuration} stereotype. */
    private static final ClassName CONFIGURATION
        = ClassName.get("org.springframework.context.annotation", "Configuration");

    /** {@code WebMvcConfigurer} callback interface. */
    private static final ClassName WEB_MVC_CONFIGURER = ClassName.get(MVC_CONFIG_ANNOTATION, "WebMvcConfigurer");

    /** {@code ApiVersionConfigurer} fluent builder. */
    private static final ClassName API_VERSION_CONFIGURER
        = ClassName.get(MVC_CONFIG_ANNOTATION, "ApiVersionConfigurer");

    /** {@code MediaType} for the media-type-parameter resolver. */
    private static final ClassName MEDIA_TYPE = ClassName.get("org.springframework.http", "MediaType");

    /** {@code @ApiInfo.versioning} header name used by the {@code HEADER} strategy. */
    private static final String VERSION_HEADER = ApiInfoConfig.Metadata.VERSION_HEADER;

    /** {@code @ApiInfo.versioning} query-parameter name used by the {@code PARAM} strategy. */
    private static final String VERSION_QUERY_PARAM = ApiInfoConfig.Metadata.VERSION_QUERY_PARAM;

    /** Version parameter name used by the {@code MEDIA_TYPE} strategy on the {@code Accept} header. */
    private static final String MEDIA_TYPE_VERSION_PARAM = "version";

    /** {@code @Configuration(proxyBeanMethods = false)} attribute. */
    private static final String PROXY_BEAN_METHODS = "proxyBeanMethods";

    /** {@code WebMvcConfigurer.configureApiVersioning} method name. */
    private static final String CONFIGURE_METHOD = "configureApiVersioning";

    private VersioningConfigEmitter() {

        // Not instantiable
    }

    /**
     * Emits the versioning configuration for the resolved
     * application metadata, or {@code null} when no configuration is
     * required (the default {@code URL} strategy, or no versioned
     * entity).
     *
     * @param  packageName   the application package.
     * @param  processorName the canonical processor name for
     *                       {@code @Generated}.
     * @param  apiInfo       the resolved application-wide API info.
     * @param  versions      the distinct API versions declared by
     *                       inner entities; the configuration is
     *                       emitted only when one is greater than 1.
     * @return               the generated configuration file, or
     *                       {@code null} when none is required.
     */
    public static @Nullable JavaFile emit(
        final String packageName, final String processorName, final ApiInfoConfig apiInfo,
        final Set<Integer> versions) {

        final String strategy = apiInfo.metadata().versioningStrategy();

        if (!hasVersioned(versions) || ApiInfoConfig.Metadata.STRATEGY_URL.equals(strategy)) {

            return null;
        }
        final TypeSpec type = TypeSpec.classBuilder(CONFIG_CLASS_NAME)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addSuperinterface(WEB_MVC_CONFIGURER)
            .addAnnotation(AnnotationSpec.builder(CONFIGURATION).addMember(PROXY_BEAN_METHODS, "$L", false).build())
            .addAnnotation(
                AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember("value", "$S", processorName).build())
            .addMethod(configureMethod(strategy, apiInfo))
            .build();
        return JavaFile.builder(packageName, type).indent("    ").skipJavaLangImports(true).build();
    }

    private static boolean hasVersioned(final Set<Integer> versions) {

        for (final int version: versions) {

            if (version > BASELINE_VERSION) {

                return true;
            }
        }
        return false;
    }

    private static MethodSpec configureMethod(final String strategy, final ApiInfoConfig apiInfo) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder(CONFIGURE_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .addParameter(API_VERSION_CONFIGURER, "configurer", Modifier.FINAL);

        switch (strategy) {

            case ApiInfoConfig.Metadata.STRATEGY_HEADER
                -> method.addStatement("configurer.useRequestHeader($S).detectSupportedVersions(true)", VERSION_HEADER);
            case ApiInfoConfig.Metadata.STRATEGY_PARAM -> method
                .addStatement("configurer.useQueryParam($S).detectSupportedVersions(true)", VERSION_QUERY_PARAM);
            case ApiInfoConfig.Metadata.STRATEGY_MEDIA_TYPE -> method.addStatement(
                "configurer.useMediaTypeParameter($T.valueOf($S), $S).detectSupportedVersions(true)", MEDIA_TYPE,
                apiInfo.metadata().vendorMediaType(), MEDIA_TYPE_VERSION_PARAM);
            default -> throw new IllegalStateException("Unexpected versioning strategy: " + strategy);
        }
        return method.build();
    }
}
