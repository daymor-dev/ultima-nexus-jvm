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
 * Builders for the {@code public} {@code @Override} template-method
 * hooks the functional-test emitters add to a generated {@code {Entity}FT}
 * — a no-arg method returning a {@code String} literal.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FtOverrideMethods {

    /** The hook naming where a collection answers its stored-row total. */
    static final String STORED_COUNT_PATH_HOOK = "getStoredCountPath";

    /** The total of a plain collection page under {@code ?total=true}. */
    private static final String RAW_TOTAL_PATH = "$.totalElementsOrNull";

    /** The total of a hypermedia collection page. */
    private static final String HAL_TOTAL_PATH = "$.page.totalElements";

    private FtOverrideMethods() {

        // Not instantiable
    }

    /**
     * Builds a {@code public} {@code @Override} no-arg method returning
     * a {@code String} literal.
     *
     * @param  name    the method name
     * @param  literal the returned string literal
     * @return         the method spec
     */
    static MethodSpec stringReturn(final String name, final String literal) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return $S", literal)
            .build();
    }

    /**
     * Builds the {@code getStoredCountPath} hook naming the JSON path of the
     * collection's stored-row total under {@code ?total=true}, which a
     * hypermedia collection nests under its page metadata.
     *
     * @param  flags the resolved surface flags
     * @return       the method spec
     */
    static MethodSpec storedCountPath(final ControllerSurfaceFlags flags) {

        if (flags.behaviour().isHateoasEnabled()) {

            return stringReturn(STORED_COUNT_PATH_HOOK, HAL_TOTAL_PATH);
        }
        return stringReturn(STORED_COUNT_PATH_HOOK, RAW_TOTAL_PATH);
    }

    /**
     * Reports whether the class under construction already declares a method,
     * so two suites sharing a hook emit it once.
     *
     * @param  typeBuilder the class under construction
     * @param  methodName  the method name
     * @return             {@code true} when the method is already declared
     */
    static boolean declares(final TypeSpec.Builder typeBuilder, final String methodName) {

        return typeBuilder.methodSpecs.stream().anyMatch(method -> methodName.equals(method.name));
    }
}
