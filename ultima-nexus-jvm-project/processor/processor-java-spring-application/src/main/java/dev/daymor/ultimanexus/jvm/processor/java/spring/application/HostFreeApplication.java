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

package dev.daymor.ultimanexus.jvm.processor.java.spring.application;

import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ApplicationClassOption;

/**
 * Generates the application's main class when the build names it through
 * {@value ApplicationClassOption#OPTION}, with no hand-written host type.
 *
 * <p>
 * The generated class is the plain {@code @SpringBootApplication} main class Spring Boot recommends in a root
 * package; component scanning, entity scanning and repository scanning start from its package. It carries no exception
 * handler: the stack's own auto-configuration (the MVC or the WebFlux one, whichever is on the classpath) registers
 * the right one, so the same generated class is correct on both stacks.
 * </p>
 *
 * <p>
 * The generator is independent of the compiler front end: the javac processor and the KSP processor each supply the
 * options, a class-existence probe, a file sink and an error sink.
 * </p>
 *
 * {@snippet :
 *
 * HostFreeApplication hostFree = new HostFreeApplication("proc.Name", options, exists, sink, errors);
 *
 * hostFree.emit();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class HostFreeApplication {

    /** The canonical name of the invoking processor. */
    private final String processorName;

    /** The processor options of the compilation. */
    private final Map<String, String> options;

    /** Tells whether a class of the given fully qualified name already exists. */
    private final Predicate<String> exists;

    /** Writes the generated file. */
    private final FileSink sink;

    /** Reports why the class cannot be generated. */
    private final Consumer<String> errors;

    /**
     * Creates the generator for one compilation.
     *
     * @param processorName the canonical processor name stamped on the generated class
     * @param options       the processor options of the compilation
     * @param exists        tells whether a class of the given fully qualified name already exists
     * @param sink          writes the generated file
     * @param errors        receives the message of every failure
     */
    public HostFreeApplication(
        final String processorName, final Map<String, String> options, final Predicate<String> exists,
        final FileSink sink, final Consumer<String> errors) {

        this.processorName = processorName;
        this.options = Collections.unmodifiableMap(new LinkedHashMap<>(options));
        this.exists = exists;
        this.sink = sink::write;
        this.errors = errors;
    }

    /**
     * Generates the named main class, or reports why it cannot be generated. Does nothing when the build names no
     * class.
     */
    public void emit() {

        final Optional<ClassName> main;

        try {

            main = ApplicationClassOption.from(options);
        } catch (final IllegalArgumentException e) {

            errors.accept(e.getMessage());
            return;
        }

        if (main.isEmpty()) {

            return;
        }
        final ClassName name = main.get();

        if (exists.test(name.canonicalName())) {

            errors.accept("-A"
                + ApplicationClassOption.OPTION
                + " names "
                + name.canonicalName()
                + ", which already exists. Delete the hand-written class or drop the option.");
            return;
        }

        try {

            sink.write(new ApplicationClassGenerator(name.packageName(), name.simpleName(), processorName).generate());
        } catch (final IOException e) {

            errors.accept("Failed to generate "
                + name.canonicalName()
                + " (is it also the name of an @GenerateApplication application?): "
                + e.getMessage());
        }
    }

    /** Writes one generated file. */
    @FunctionalInterface
    public interface FileSink {

        /**
         * Writes the file.
         *
         * @param  file        the generated file
         * @throws IOException when the file cannot be written
         */
        void write(JavaFile file) throws IOException;
    }
}
