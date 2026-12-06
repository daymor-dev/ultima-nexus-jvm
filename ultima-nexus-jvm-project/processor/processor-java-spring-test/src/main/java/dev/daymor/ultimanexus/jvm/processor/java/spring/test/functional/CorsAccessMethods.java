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
import org.jspecify.annotations.Nullable;

/**
 * Emits the {@code FTCorsPreflightTest} template-method overrides on a
 * generated {@code {Entity}FT} for an entity carrying a per-entity
 * {@code @Secured(cors = @Cors(...))} overlay with an explicit
 * non-wildcard origin.
 *
 * <p>
 * The generated {@code getCorsEnabledPath()} / {@code corsAllowedOrigin()}
 * / {@code corsAllowedMethod()} supply the collection path, a concrete
 * allowed origin, and an allowed method from the resolved
 * {@link CorsPlan}; the mixin drives the accepting and rejecting
 * preflight assertions against them.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class CorsAccessMethods {

    private CorsAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the CORS preflight suite should be mixed in: the
     * entity resolved a {@link CorsPlan} (a per-entity {@code @Cors}
     * overlay with an explicit non-wildcard origin).
     *
     * @param  plan the resolved CORS plan, or {@code null}
     * @return      {@code true} when the suite applies
     */
    static boolean applies(final @Nullable CorsPlan plan) {

        return plan != null;
    }

    /**
     * Adds the CORS preflight template-method overrides to the builder
     * when the suite applies; otherwise leaves the builder untouched.
     *
     * @param typeBuilder the FT class builder
     * @param plan        the resolved CORS plan, or {@code null}
     */
    static void addAll(final TypeSpec.Builder typeBuilder, final @Nullable CorsPlan plan) {

        if (plan == null) {

            return;
        }
        typeBuilder.addMethod(stringConstantMethod("getCorsEnabledPath", plan.path()));
        typeBuilder.addMethod(stringConstantMethod("corsAllowedOrigin", plan.allowedOrigin()));
        typeBuilder.addMethod(stringConstantMethod("corsAllowedMethod", plan.allowedMethod()));
    }

    private static MethodSpec stringConstantMethod(final String name, final String value) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return $S", value)
            .build();
    }
}
