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

package dev.daymor.ultimanexus.jvm.processor.java.spring.application;

import java.io.IOException;
import java.io.StringWriter;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.lang.model.SourceVersion;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.migration.FrameworkTables;
import dev.daymor.ultimanexus.jvm.processor.common.migration.MigrationLock;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves {@link ApplicationProcessor} declares every migration lock option, so a build compiled with {@code -Werror}
 * accepts them.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ApplicationProcessorOptionsTest {

    @Test
    void declaresEveryOptionConstantOfTheMigrationLock() throws IllegalAccessException {

        final List<String> options = new ArrayList<>();

        for (final Field field: MigrationLock.class.getDeclaredFields()) {

            final int modifiers = field.getModifiers();

            if (Modifier.isPublic(modifiers) && Modifier.isStatic(modifiers) && field.getName().endsWith("OPTION")) {

                options.add((String) field.get(null));
            }
        }

        assertThat(options).contains(MigrationLock.OPTION, MigrationLock.RETIRED_OPTION);
        assertThat(new ApplicationProcessor().getSupportedOptions()).containsAll(options);
    }

    @Test
    void declaresOnlyOptionNamesJavacAccepts() {

        // javac refuses a whole compilation for a key that is not a dot-separated sequence of identifiers, such as one
        // with a hyphen, before any processor runs.
        for (final String option: new ApplicationProcessor().getSupportedOptions()) {

            assertThat(option.split("\\.", -1)).as("the segments of option %s", option)
                .allMatch(SourceVersion::isIdentifier);
        }
    }

    @Test
    void declaresEveryFrameworkTableOption() {

        assertThat(new ApplicationProcessor().getSupportedOptions()).containsAll(FrameworkTables.options())
            .contains(FrameworkTables.OPTION, FrameworkTables.PGVECTOR_DIMENSION_OPTION);
    }

    @Test
    void compilesWithWerrorAndTheRetiredOption(@TempDir final Path directory) throws IOException {

        final JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        final Path output = Files.createDirectory(directory.resolve("out"));
        final JavaFileObject source
            = new SimpleJavaFileObject(URI.create("string:///Plain.java"), JavaFileObject.Kind.SOURCE) {

                @Override
                public CharSequence getCharContent(final boolean ignoreEncodingErrors) {

                    return "class Plain {}";
                }
            };
        final DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        final JavaCompiler.CompilationTask task = compiler.getTask(new StringWriter(), null, diagnostics,
            List.of("-Werror", "-proc:only", "-d", output.toString(),
                "-A" + MigrationLock.RETIRED_OPTION + "=track_embedding",
                "-A" + FrameworkTables.OPTION + "=transition-history,background-jobs",
                "-A" + MigrationLock.OPTION + "=" + directory.resolve("migration.lock")),
            null, List.of(source));
        task.setProcessors(List.of(new ApplicationProcessor()));

        final boolean success = task.call();

        assertThat(diagnostics.getDiagnostics()).extracting(Diagnostic::getKind)
            .doesNotContain(Diagnostic.Kind.WARNING, Diagnostic.Kind.MANDATORY_WARNING);
        assertThat(success).isTrue();
    }
}
