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
import java.io.StringWriter;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ApplicationClassOption;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the application processor generates the main class named by {@value ApplicationClassOption#OPTION} with no
 * hand-written host type, and reports a clear error when it cannot.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HostFreeApplicationTest {

    /** The main class the build names. */
    private static final String MAIN = "com.example.shop.ShopApplication";

    /** The refusal message fragment. */
    private static final String EXISTS = "already exists";

    /** Where the main class is written. */
    private static final String MAIN_FILE = "com/example/shop/ShopApplication.java";

    /** A type the compilation holds, unrelated to the main class. */
    private static final String PLAIN = "com.example.shop.Plain";

    /** Its source. */
    private static final String PLAIN_SOURCE = "package com.example.shop; class Plain {}";

    private static JavaFileObject source(final String name, final String code) {

        return new SimpleJavaFileObject(URI.create("string:///" + name.replace('.', '/') + ".java"),
            JavaFileObject.Kind.SOURCE) {

            @Override
            public CharSequence getCharContent(final boolean ignoreEncodingErrors) {

                return code;
            }
        };
    }

    private static Result compile(final Path directory, final List<String> options, final JavaFileObject... sources)
        throws IOException {

        final Path generated = Files.createDirectory(directory.resolve("gen"));
        final Path output = Files.createDirectory(directory.resolve("out"));
        final List<String> arguments
            = new ArrayList<>(List.of("-proc:only", "-d", output.toString(), "-s", generated.toString()));
        arguments.addAll(options);
        final DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        final JavaCompiler.CompilationTask task = ToolProvider.getSystemJavaCompiler()
            .getTask(new StringWriter(), null, diagnostics, arguments, null, List.of(sources));
        task.setProcessors(List.of(new ApplicationProcessor()));
        return new Result(task.call(), diagnostics.getDiagnostics(), generated);
    }

    private static String optionArgument(final String value) {

        return "-A" + ApplicationClassOption.OPTION + "=" + value;
    }

    @Test
    void generatesTheNamedMainClassFromNothingButTheOption(@TempDir final Path directory) throws IOException {

        final Result result = compile(directory, List.of(optionArgument(MAIN)), source(PLAIN, PLAIN_SOURCE));

        // Spring Boot is not on this module's test classpath, so javac cannot resolve the generated class's own
        // imports; that is the only thing that may fail here, never the processor.
        assertThat(result.errors()).doesNotContain(ApplicationClassOption.OPTION).doesNotContain(EXISTS);
        assertThat(result.generated().resolve(MAIN_FILE)).content()
            .contains("package com.example.shop;")
            .contains("@SpringBootApplication")
            .contains("public final class ShopApplication")
            .contains("SpringApplication.run(ShopApplication.class, args)")
            .doesNotContain("ExceptionHandler");
    }

    @Test
    void generatesNothingWithoutTheOption(@TempDir final Path directory) throws IOException {

        final Result result = compile(directory, List.of(), source(PLAIN, PLAIN_SOURCE));

        assertThat(result.success()).isTrue();
        assertThat(result.generated().resolve(MAIN_FILE)).doesNotExist();
    }

    @Test
    void reportsAnInvalidClassName(@TempDir final Path directory) throws IOException {

        final Result result
            = compile(directory, List.of(optionArgument("ShopApplication")), source(PLAIN, PLAIN_SOURCE));

        assertThat(result.success()).isFalse();
        assertThat(result.errors()).contains(ApplicationClassOption.OPTION);
    }

    @Test
    void refusesToOverwriteExistingClass(@TempDir final Path directory) throws IOException {

        final Result result = compile(directory, List.of(optionArgument(MAIN)),
            source(MAIN, "package com.example.shop; public class ShopApplication {}"));

        assertThat(result.success()).isFalse();
        assertThat(result.errors()).contains(EXISTS);
    }

    @Test
    void declaresTheOptionSoWerrorBuildsAcceptIt() {

        assertThat(new ApplicationProcessor().getSupportedOptions()).contains(ApplicationClassOption.OPTION);
    }

    private record Result(boolean success, List<Diagnostic<? extends JavaFileObject>> diagnostics, Path generated) {

        String errors() {

            return diagnostics.stream()
                .filter(diagnostic -> diagnostic.getKind() == Diagnostic.Kind.ERROR)
                .map(diagnostic -> diagnostic.getMessage(null))
                .reduce("", String::concat);
        }
    }
}
