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

import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Compiles a source file and captures how the neutral model sees the declared
 * type.
 *
 * <p>
 * Running the real compiler is the point: a mocked element model would only
 * prove the wrapper is self-consistent, whereas this proves it agrees with
 * javac.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SourceModelProbe {

    private SourceModelProbe() {

        // Not instantiable
    }

    /**
     * Compiles one type and returns the neutral model's view of it.
     *
     * @param  tempDir     the directory to compile in
     * @param  className   the simple name of the declared type
     * @param  source      the source to compile
     * @return             the captured view
     * @throws IOException when the sources cannot be written
     */
    static JavacSourceModelIT.CapturedType capture(final Path tempDir, final String className, final String source)
        throws IOException {

        final Path sourceDir = tempDir.resolve("src");
        final Path classesDir = tempDir.resolve("classes");
        final Path packageDir = sourceDir.resolve("test/model");
        Files.createDirectories(packageDir);
        Files.createDirectories(classesDir);

        final Path sourceFile = packageDir.resolve(className + ".java");
        Files.writeString(sourceFile, source);

        final AtomicReference<JavacSourceModelIT.CapturedType> captured = new AtomicReference<>();
        final JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();

        try (StandardJavaFileManager fileManager = compiler.getStandardFileManager(null, null, null)) {

            fileManager.setLocationFromPaths(StandardLocation.CLASS_OUTPUT, List.of(classesDir));

            final JavaCompiler.CompilationTask task
                = compiler.getTask(null, fileManager, null, null, null, fileManager.getJavaFileObjects(sourceFile));
            task.setProcessors(List.of(new CapturingProcessor("test.model." + className, captured)));
            task.call();
        }
        return captured.get();
    }

    /** Captures the neutral view of one named type during processing. */
    private static final class CapturingProcessor extends AbstractProcessor {

        /** The qualified name of the type to capture. */
        private final String targetName;

        /** Where the captured view is published. */
        private final AtomicReference<JavacSourceModelIT.CapturedType> sink;

        CapturingProcessor(final String targetName, final AtomicReference<JavacSourceModelIT.CapturedType> sink) {

            super();
            this.targetName = targetName;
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

            final TypeElement target = processingEnv.getElementUtils().getTypeElement(targetName);

            if (target != null && sink.get() == null) {

                final SourceType type = new JavacSourceType(target);
                sink.set(JavacSourceModelIT.CapturedType.from(type));
            }
            return false;
        }
    }
}
