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

import com.squareup.javapoet.ClassName;

/**
 * {@link ClassName} constants for JDK functional types emitted into
 * generated code.
 *
 * <p>
 * Kept apart from the Spring and framework names: these are neither, and
 * a registry that holds everything grows without a natural stopping
 * point.
 * </p>
 *
 * {@snippet :
 *
 * ParameterizedTypeName predicate = ParameterizedTypeName.get(JdkClassNames.PREDICATE, entityType);
 * }
 *
 * @author Malcolm Rozé
 * @see    SpringClassNames
 * @since  0.9.0
 */
public final class JdkClassNames {

    /** {@code java.util.function}. */
    private static final String JAVA_UTIL_FUNCTION = "java.util.function";

    /** {@code java.util.function.Predicate}. */
    public static final ClassName PREDICATE = ClassName.get(JAVA_UTIL_FUNCTION, "Predicate");

    /** {@code java.util.function.Function}. */
    public static final ClassName FUNCTION = ClassName.get(JAVA_UTIL_FUNCTION, "Function");

    private JdkClassNames() {

        // Not instantiable
    }
}
