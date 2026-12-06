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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.io.IOException;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.ToolProvider;

/**
 * Compiles a generated class with {@code javac} against stand-in sources of the types it refers to.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class StubCompilation {

    /** The source file suffix. */
    private static final String JAVA = ".java";

    private StubCompilation() {

        // Not instantiable
    }

    /**
     * Compiles the sources and returns what {@code javac} reported as errors.
     *
     * @param  directory   the scratch directory the sources and classes are written to.
     * @param  sources     the source text by fully-qualified class name.
     * @return             the error messages; empty when everything compiles.
     * @throws IOException when a source cannot be written.
     */
    static List<String> errors(final Path directory, final Map<String, String> sources) throws IOException {

        final List<String> files = new ArrayList<>();

        for (final Map.Entry<String, String> source: sources.entrySet()) {

            final Path file = directory.resolve(source.getKey().replace('.', '/') + JAVA);
            Files.createDirectories(file.getParent());
            files.add(Files.writeString(file, source.getValue()).toString());
        }
        final JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        final DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        final Path classes = Files.createDirectories(directory.resolve("classes"));

        compiler
            .getTask(new StringWriter(), null, diagnostics, List.of("-proc:none", "-d", classes.toString()), null,
                compiler.getStandardFileManager(null, null, null).getJavaFileObjectsFromStrings(files))
            .call();
        return diagnostics.getDiagnostics()
            .stream()
            .filter(diagnostic -> diagnostic.getKind() == Diagnostic.Kind.ERROR)
            .map(diagnostic -> diagnostic.getMessage(null))
            .toList();
    }
}
