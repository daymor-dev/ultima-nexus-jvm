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

package dev.daymor.ultimanexus.jvm.processor.source.javac;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.TypeElement;
import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.StandardLocation;
import javax.tools.ToolProvider;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies cross-type lookup through the neutral environment, against a real
 * compiler.
 *
 * <p>
 * Cross-type lookup is what the remaining structural readers need — resolving a
 * type named only by a string, rather than one handed in as a declaration. It
 * cannot be proven with mocks, because the whole question is whether the real
 * compiler's symbol table answers the name.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JavacSourceEnvironmentIT {

    /** The package every compiled probe source declares. */
    private static final String PACKAGE_LINE = "package test.model;\n\n";

    /** The qualified name of the type compiled by the probes. */
    private static final String VOUCHER_FQN = "test.model.Voucher";

    /** The source every probe compiles. */
    private static final String VOUCHER_SOURCE = PACKAGE_LINE + "public record Voucher(String code) {}\n";

    /** A platform type the classpath probe resolves. */
    private static final String UUID_FQN = "java.util.UUID";

    @Test
    @DisplayName("Should resolve a type compiled in the same round")
    void shouldResolveTypeCompiledInSameRound(@TempDir final Path tempDir) throws IOException {

        // Act
        final Lookup lookup = lookUp(tempDir, VOUCHER_SOURCE, VOUCHER_FQN);

        // Assert
        assertThat(lookup.found()).isTrue();
        assertThat(lookup.qualifiedName()).isEqualTo(VOUCHER_FQN);
        assertThat(lookup.shape()).isEqualTo(SourceShape.RECORD);
    }

    @Test
    @DisplayName("Should resolve a type from the platform classpath")
    void shouldResolveTypeFromPlatformClasspath(@TempDir final Path tempDir) throws IOException {

        // Act
        final Lookup lookup = lookUp(tempDir, VOUCHER_SOURCE, UUID_FQN);

        // Assert
        assertThat(lookup.found()).isTrue();
        assertThat(lookup.qualifiedName()).isEqualTo(UUID_FQN);
    }

    @Test
    @DisplayName("Should report an unknown qualified name as absent")
    void shouldReportUnknownNameAsAbsent(@TempDir final Path tempDir) throws IOException {

        // Act
        final Lookup lookup = lookUp(tempDir, VOUCHER_SOURCE, "test.model.NoSuchType");

        // Assert
        assertThat(lookup.found()).isFalse();
    }

    private static Lookup lookUp(final Path tempDir, final String source, final String soughtName) throws IOException {

        final Path packageDir = tempDir.resolve("src/test/model");
        final Path classesDir = tempDir.resolve("classes");
        Files.createDirectories(packageDir);
        Files.createDirectories(classesDir);

        final Path sourceFile = packageDir.resolve("Voucher.java");
        Files.writeString(sourceFile, source);

        final AtomicReference<Lookup> captured = new AtomicReference<>();
        final JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();

        try (StandardJavaFileManager fileManager = compiler.getStandardFileManager(null, null, null)) {

            fileManager.setLocationFromPaths(StandardLocation.CLASS_OUTPUT, List.of(classesDir));

            final JavaCompiler.CompilationTask task
                = compiler.getTask(null, fileManager, null, null, null, fileManager.getJavaFileObjects(sourceFile));
            task.setProcessors(List.of(new LookupProcessor(soughtName, captured)));
            task.call();
        }
        return captured.get();
    }

    /**
     * What the environment answered for one sought name.
     *
     * @param found         whether the name resolved
     * @param qualifiedName the resolved type's qualified name, or empty
     * @param shape         the resolved type's shape, or {@code null}
     */
    record Lookup(boolean found, String qualifiedName, SourceShape shape) {}

    /** Resolves one name through the neutral environment during processing. */
    private static final class LookupProcessor extends AbstractProcessor {

        /** The qualified name to resolve. */
        private final String soughtName;

        /** Where the lookup result is published. */
        private final AtomicReference<Lookup> sink;

        LookupProcessor(final String soughtName, final AtomicReference<Lookup> sink) {

            super();
            this.soughtName = soughtName;
            this.sink = sink;
        }

        @Override
        public Set<String> getSupportedAnnotationTypes() {

            return Set.of("*");
        }

        @Override
        public SourceVersion getSupportedSourceVersion() {

            return SourceVersion.latestSupported();
        }

        @Override
        public boolean process(final Set<? extends TypeElement> annotations, final RoundEnvironment roundEnv) {

            if (sink.get() != null) {

                return false;
            }
            final Optional<SourceType> resolved = new JavacSourceEnvironment(processingEnv).findType(soughtName);

            sink.set(new Lookup(resolved.isPresent(), resolved.map(SourceType::qualifiedName).orElse(""),
                resolved.map(SourceType::shape).orElse(null)));
            return false;
        }
    }
}
