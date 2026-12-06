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

package dev.daymor.ultimanexus.jvm.processor.common.extract;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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

import com.squareup.javapoet.AnnotationSpec;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.javac.JavacSourceType;

/**
 * Compiles a type and runs the production property extractor over it.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ExtractionProbe {

    /** Annotation packages the extractor does not propagate. */
    private static final Set<String> EXCLUDED_PACKAGES = Set.of("lombok");

    /** The source package every probe type declares. */
    private static final String SOURCE_PACKAGE = "test.model";

    /** The extension every written probe source carries. */
    private static final String JAVA_EXTENSION = ".java";

    private ExtractionProbe() {

        // Not instantiable
    }

    /**
     * Compiles a single type and reports what the extractor read from it.
     *
     * @param  tempDir     the directory to compile in
     * @param  className   the simple name of the declared type
     * @param  source      the source to compile
     * @return             what the extractor saw
     * @throws IOException when the source cannot be written
     */
    static PropertyReaderEquivalenceIT.ExtractionOutcome extract(
        final Path tempDir, final String className, final String source)
        throws IOException {

        return extract(tempDir, className, source, Map.of());
    }

    /**
     * Compiles a type and reports what the extractor read from it.
     *
     * @param  tempDir     the directory to compile in
     * @param  className   the simple name of the declared type
     * @param  source      the source to compile
     * @param  companions  further types compiled alongside, keyed by simple
     *                     name, so a relationship probe can point at a real
     *                     entity
     * @return             what the extractor saw
     * @throws IOException when the sources cannot be written
     */
    static PropertyReaderEquivalenceIT.ExtractionOutcome extract(
        final Path tempDir, final String className, final String source, final Map<String, String> companions)
        throws IOException {

        final Path sourceDir = tempDir.resolve("src");
        final Path classesDir = tempDir.resolve("classes");
        final Path packageDir = sourceDir.resolve("test/model");
        Files.createDirectories(packageDir);
        Files.createDirectories(classesDir);

        final List<Path> sourceFiles = new ArrayList<>();
        final Path sourceFile = packageDir.resolve(className + JAVA_EXTENSION);
        Files.writeString(sourceFile, source);
        sourceFiles.add(sourceFile);

        for (final Map.Entry<String, String> companion: companions.entrySet()) {

            final Path companionFile = packageDir.resolve(companion.getKey() + JAVA_EXTENSION);
            Files.writeString(companionFile, companion.getValue());
            sourceFiles.add(companionFile);
        }

        final AtomicReference<PropertyReaderEquivalenceIT.ExtractionOutcome> captured = new AtomicReference<>();
        final JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();

        try (StandardJavaFileManager fileManager = compiler.getStandardFileManager(null, null, null)) {

            fileManager.setLocationFromPaths(StandardLocation.CLASS_OUTPUT, List.of(classesDir));

            final JavaCompiler.CompilationTask task = compiler.getTask(null, fileManager, null, null, null,
                fileManager.getJavaFileObjectsFromPaths(sourceFiles));
            task.setProcessors(List.of(new ExtractingProcessor(SOURCE_PACKAGE + '.' + className, captured)));
            task.call();
        }
        return captured.get();
    }

    /** Runs the extractor over one named type during processing. */
    private static final class ExtractingProcessor extends AbstractProcessor {

        /** The qualified name of the type to read. */
        private final String targetName;

        /** Where the outcome is published. */
        private final AtomicReference<PropertyReaderEquivalenceIT.ExtractionOutcome> sink;

        ExtractingProcessor(
            final String targetName, final AtomicReference<PropertyReaderEquivalenceIT.ExtractionOutcome> sink) {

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

            if (target == null || sink.get() != null) {

                return false;
            }

            final List<PropertyDescriptor> properties = SourcePropertyReader.read(new JavacSourceType(target), "",
                Set.of(), EXCLUDED_PACKAGES, EntityGenerationExtensions.empty());

            sink.set(new PropertyReaderEquivalenceIT.ExtractionOutcome(names(properties), annotationNames(properties),
                relationships(properties), relationshipDetails(properties)));
            return false;
        }

        private static List<String> names(final List<PropertyDescriptor> properties) {

            return properties.stream().map(PropertyDescriptor::fieldName).toList();
        }

        private static List<String> annotationNames(final List<PropertyDescriptor> properties) {

            return properties.stream()
                .flatMap(property -> property.annotations().stream())
                .map(AnnotationSpec::toString)
                .map(text -> text.replace("@", ""))
                .sorted()
                .toList();
        }

        private static List<String> relationships(final List<PropertyDescriptor> properties) {

            return properties.stream()
                .filter(PropertyDescriptor::isRelationship)
                .map(property -> property.fieldName()
                    + '='
                    + property.relationship().type()
                    + "->"
                    + property.relationship().targetEntityType())
                .toList();
        }

        private static List<String> relationshipDetails(final List<PropertyDescriptor> properties) {

            return properties.stream()
                .filter(PropertyDescriptor::isRelationship)
                .map(ExtractingProcessor::describeMapping)
                .toList();
        }

        private static String describeMapping(final PropertyDescriptor property) {

            final RelationshipDescriptor relationship = property.relationship();

            return property.fieldName()
                + '='
                + relationship.type()
                + " mappedBy="
                + relationship.mappedBy()
                + " orphanRemoval="
                + relationship.orphanRemoval();
        }
    }
}
