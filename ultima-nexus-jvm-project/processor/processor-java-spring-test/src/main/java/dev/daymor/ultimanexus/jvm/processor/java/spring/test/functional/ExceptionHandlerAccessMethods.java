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

import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;

/**
 * Emits the {@code FTExceptionHandlerTest} template-method override on
 * a generated {@code {Entity}FT}.
 *
 * <p>
 * The exception-handler suite verifies that a GET against a
 * non-existent resource is mapped to an RFC 9457 problem-detail
 * response ({@code status} 404, {@code title} {@code not_found}) by the
 * framework's global handler. The only template method it requires is
 * {@code getNotFoundRequestPath()}, which this contributes by composing
 * the entity base path with the well-known non-existent id path the
 * functional emitter already supplies.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ExceptionHandlerAccessMethods {

    private ExceptionHandlerAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the exception-handler suite should be mixed in.
     *
     * <p>
     * The single 404 test issues an unauthenticated GET against a
     * non-existent id, so the resource must expose a {@code findById}
     * surface for the request to reach the global handler rather than a
     * static 404. A secured resource rejects the unauthenticated probe
     * with a 401 at the security filter before the not-found handler
     * runs, so the suite is skipped there — the secured suite already
     * asserts that 401.
     * </p>
     *
     * @param  flags the resolved surface flags
     * @return       {@code true} when the suite applies
     */
    static boolean applies(final ControllerSurfaceFlags flags) {

        return flags.reads().hasFindById() && !flags.contract().isSecured();
    }

    /**
     * Adds the exception-handler template-method override to the builder
     * when the suite applies; otherwise leaves the builder untouched.
     *
     * @param typeBuilder the FT class builder
     * @param flags       the resolved surface flags
     */
    static void addAll(final TypeSpec.Builder typeBuilder, final ControllerSurfaceFlags flags) {

        if (applies(flags)) {

            typeBuilder.addMethod(notFoundRequestPathOverride());
        }
    }

    private static MethodSpec notFoundRequestPathOverride() {

        return MethodSpec.methodBuilder("getNotFoundRequestPath")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return getBasePath() + $S + getNonExistentIdPath()", "/")
            .build();
    }
}
