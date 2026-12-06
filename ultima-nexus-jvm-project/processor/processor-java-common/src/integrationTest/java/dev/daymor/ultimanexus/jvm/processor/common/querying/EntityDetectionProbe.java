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

package dev.daymor.ultimanexus.jvm.processor.common.querying;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.StandardLocation;
import javax.tools.ToolProvider;

import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.javac.JavacSourceProperty;

/**
 * Compiles a type and asks both entity-target resolvers about its field.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class EntityDetectionProbe {

    private EntityDetectionProbe() {

        // Not instantiable
    }

    /**
     * Compiles a holder type and reports what each resolver decided about the
     * type its single field points at.
     *
     * @param  tempDir     the directory to compile in
     * @param  className   the simple name of the holder type
     * @param  source      the source to compile
     * @return             what each resolver decided
     * @throws IOException when the sources cannot be written
     */
    static Detection detect(final Path tempDir, final String className, final String source) throws IOException {

        final Path packageDir = tempDir.resolve("src/test/model");
        final Path classesDir = tempDir.resolve("classes");
        Files.createDirectories(packageDir);
        Files.createDirectories(classesDir);

        final Path sourceFile = packageDir.resolve(className + ".java");
        Files.writeString(sourceFile, source);

        final AtomicReference<Detection> captured = new AtomicReference<>();
        final JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();

        try (StandardJavaFileManager fileManager = compiler.getStandardFileManager(null, null, null)) {

            fileManager.setLocationFromPaths(StandardLocation.CLASS_OUTPUT, List.of(classesDir));

            final List<String> options = List.of("-classpath", System.getProperty("java.class.path"));
            final JavaCompiler.CompilationTask task
                = compiler.getTask(null, fileManager, null, options, null, fileManager.getJavaFileObjects(sourceFile));
            task.setProcessors(List.of(new DetectingProcessor("test.model." + className, captured)));
            task.call();
        }
        return captured.get();
    }

    /**
     * What the resolver decided about one relationship target.
     *
     * @param resolved whether the target was recognised as an entity
     */
    record Detection(boolean resolved) {}

    /** Runs both resolvers over the holder's single field. */
    private static final class DetectingProcessor extends AbstractProcessor {

        /** The qualified name of the holder type. */
        private final String targetName;

        /** Where the decision is published. */
        private final AtomicReference<Detection> sink;

        DetectingProcessor(final String targetName, final AtomicReference<Detection> sink) {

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

            final TypeElement holder = processingEnv.getElementUtils().getTypeElement(targetName);

            if (holder == null || sink.get() != null) {

                return false;
            }

            for (final Element enclosed: holder.getEnclosedElements()) {

                if (enclosed instanceof final VariableElement field && enclosed.getKind() == ElementKind.FIELD) {

                    sink.set(decide(field));
                    return false;
                }
            }
            return false;
        }

        private static Detection decide(final VariableElement field) {

            final boolean resolved
                = SourceEntityTypeDetector
                    .resolveEntityType(
                        new JavacSourceProperty(field, field.asType(), field.getSimpleName().toString()).type(),
                        EntityGenerationExtensions.empty())
                    .isPresent();
            return new Detection(resolved);
        }
    }
}
