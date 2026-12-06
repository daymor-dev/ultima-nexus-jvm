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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityCorsConfig;

/**
 * Codegen helper that weaves Spring MVC's
 * {@code @CrossOrigin} onto the generated controller from the
 * resolved {@link SecurityCorsConfig}.
 *
 * <p>
 * Only emits the annotation when
 * {@link SecurityCorsConfig#overridesRuntime()} returns
 * {@code true} — i.e. at least one of {@code origins},
 * {@code methods}, {@code headers}, or {@code allowCredentials}
 * differs from the inherit default. The runtime
 * {@code CorsConfigurationSource} keeps applying to every
 * controller that does not carry the annotation.
 * </p>
 *
 * <p>
 * Empty list attributes are omitted from the emitted annotation
 * — Spring's {@code @CrossOrigin} treats an absent attribute as
 * "inherit", which matches the framework's semantics. Specifying
 * an explicit empty array would lock the controller into a
 * "no origins / no methods" stance.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    SecurityCorsConfig
 * @since  0.9.0
 */
public final class SecurityCorsControllerSupport {

    /** Spring MVC's web-bind-annotation package — home of {@code @CrossOrigin} and {@code RequestMethod}. */
    private static final String WEB_BIND_ANNOTATION_PACKAGE = "org.springframework.web.bind.annotation";

    /** Spring MVC's {@code @CrossOrigin} annotation. */
    private static final ClassName CROSS_ORIGIN = ClassName.get(WEB_BIND_ANNOTATION_PACKAGE, "CrossOrigin");

    /** Spring MVC's {@code RequestMethod} enum — referenced by {@code @CrossOrigin.methods()}. */
    private static final ClassName REQUEST_METHOD = ClassName.get(WEB_BIND_ANNOTATION_PACKAGE, "RequestMethod");

    private SecurityCorsControllerSupport() {

        // Not instantiable
    }

    /**
     * Adds {@code @CrossOrigin} to the controller builder when the
     * resolved {@link SecurityCorsConfig} overrides the runtime
     * configuration. No-op otherwise (including when security is
     * disabled).
     *
     * @param builder the controller builder.
     * @param config  the resolved per-entity security config.
     */
    public static void addCrossOriginIfNeeded(final TypeSpec.Builder builder, final SecurityConfig config) {

        if (!config.enabled()) {

            return;
        }
        final SecurityCorsConfig cors = config.cors();

        if (!cors.overridesRuntime()) {

            return;
        }
        builder.addAnnotation(buildCrossOrigin(cors));
    }

    private static AnnotationSpec buildCrossOrigin(final SecurityCorsConfig cors) {

        final AnnotationSpec.Builder annotation = AnnotationSpec.builder(CROSS_ORIGIN);
        addStringArrayMember(annotation, "origins", cors.origins());
        addRequestMethodArrayMember(annotation, cors.methods());
        addStringArrayMember(annotation, "allowedHeaders", cors.headers());

        if (cors.allowCredentials()) {

            annotation.addMember("allowCredentials", "$S", "true");
        }
        return annotation.build();
    }

    private static void addStringArrayMember(
        final AnnotationSpec.Builder annotation, final String memberName, final List<String> values) {

        if (values.isEmpty()) {

            return;
        }
        final CodeBlock.Builder body = CodeBlock.builder().add("{");
        boolean first = true;

        for (final String value: values) {

            if (!first) {

                body.add(", ");
            }
            body.add("$S", value);
            first = false;
        }
        body.add("}");
        annotation.addMember(memberName, body.build());
    }

    private static
        void addRequestMethodArrayMember(final AnnotationSpec.Builder annotation, final List<String> methods) {

        if (methods.isEmpty()) {

            return;
        }
        final CodeBlock.Builder body = CodeBlock.builder().add("{");
        boolean first = true;

        for (final String method: methods) {

            if (!first) {

                body.add(", ");
            }
            body.add("$T.$N", REQUEST_METHOD, method);
            first = false;
        }
        body.add("}");
        annotation.addMember("methods", body.build());
    }
}
