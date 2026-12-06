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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.EmitterSupport;

/**
 * Emits the {@code FTOpenApiDeprecationHeadersTest} template-method
 * override on a generated {@code {Entity}FT} for an entity carrying
 * {@code @ApiMeta(deprecated = true, ...)}.
 *
 * <p>
 * The generated {@code getDeprecatedEndpointPath()} returns the entity's
 * collection path; the mixin issues a {@code GET} against it and asserts
 * the RFC 9745 {@code Deprecation}, RFC 8594 {@code Sunset} and RFC 8288
 * {@code Link} successor-version headers the generated controller weaves
 * onto every operation of a deprecated entity.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class OpenApiDeprecationAccessMethods {

    private OpenApiDeprecationAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the OpenAPI deprecation-headers suite should be
     * mixed in: the entity is deprecated via {@code @ApiMeta} and the
     * OpenAPI starter is on the test classpath.
     *
     * @param  flags the resolved surface flags
     * @return       {@code true} when the suite applies
     */
    static boolean applies(final ControllerSurfaceFlags flags) {

        return flags.contract().isDeprecated() && flags.classpath().openapi();
    }

    /**
     * Adds the deprecated-endpoint-path override to the builder when the
     * suite applies; otherwise leaves the builder untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        if (applies(flags)) {

            typeBuilder.addMethod(deprecatedEndpointPathMethod(EmitterSupport.apiPath(metadata.restPath())));
        }
    }

    private static MethodSpec deprecatedEndpointPathMethod(final String path) {

        return MethodSpec.methodBuilder("getDeprecatedEndpointPath")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return $S", path)
            .build();
    }
}
