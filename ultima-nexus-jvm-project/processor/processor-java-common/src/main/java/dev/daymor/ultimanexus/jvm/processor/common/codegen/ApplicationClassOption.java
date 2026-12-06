/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.processor.common.codegen;

import java.util.Map;
import java.util.Optional;

import javax.lang.model.SourceVersion;

import com.squareup.javapoet.ClassName;

/**
 * The build option naming the application's main class when no hand-written host type declares it.
 *
 * <p>
 * Spring Boot recommends one main class in a root package above the application's other classes. This option names
 * that class by its fully qualified name; the application processor then generates it, so an application whose main
 * class is a plain {@code @SpringBootApplication} has no hand-written file for it. The option is read by every
 * processor that needs to know the main class (the application processor to generate it, the test processor to point
 * generated tests at it).
 * </p>
 *
 * {@snippet :
 *
 * // build.gradle.kts
 * // tasks.withType<JavaCompile> {
 * //     options.compilerArgs.add("-Aultimanexus.application.class=com.example.ShopApplication")
 * // }
 * Optional<ClassName> main = ApplicationClassOption.from(processingEnv.getOptions());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ApplicationClassOption {

    /** The processor option holding the fully qualified main class name. */
    public static final String OPTION = "ultimanexus.application.class";

    private ApplicationClassOption() {

        // Not instantiable
    }

    /**
     * Reads the main class named by the build, if any.
     *
     * @param  options                  the processor options
     * @return                          the main class, or empty when the option is absent or blank
     * @throws IllegalArgumentException when the value is not a valid class name in a named package
     */
    public static Optional<ClassName> from(final Map<String, String> options) {

        final String value = options.get(OPTION);

        if (value == null || value.isBlank()) {

            return Optional.empty();
        }
        final String name = value.trim();
        final int lastDot = name.lastIndexOf('.');

        if (lastDot <= 0 || !SourceVersion.isName(name)) {

            throw new IllegalArgumentException(
                "-A" + OPTION + " must be a fully qualified class name in a named package, but was '" + name + "'");
        }
        return Optional.of(ClassName.get(name.substring(0, lastDot), name.substring(lastDot + 1)));
    }
}
